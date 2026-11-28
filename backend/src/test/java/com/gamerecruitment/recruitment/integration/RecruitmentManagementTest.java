package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.gamerecruitment.recruitment.adapter.persistence.TransactionalRecruitmentCommands;
import com.gamerecruitment.recruitment.application.*;
import java.util.concurrent.*;
import java.sql.Timestamp;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import static org.mockito.Mockito.*;

class RecruitmentManagementTest extends ApiTestSupport {
  @Autowired TransactionalRecruitmentCommands transactions;
  @Autowired ManageRecruitment manage;
  @Autowired JoinRecruitment join;
  @Autowired CancelParticipation cancel;
  @Autowired javax.sql.DataSource dataSource;
  @MockitoSpyBean PlatformTransactionManager manager;
  @Test void commitFailureRollsBackManagementAndReturns503() throws Exception {
    String path=fixture();var owner=login("manage_owner");var csrf=csrf();
    doAnswer(invocation->{manager.rollback(invocation.getArgument(0));throw new TransactionSystemException("simulated commit failure");}).when(manager).commit(any());
    send(path+"/cancel",null,csrf,owner).andExpect(status().isServiceUnavailable());
    assertFalse(jdbc.queryForObject("select cancelled from recruitments",Boolean.class));
  }
  String attempt(Runnable action) {
    try{transactions.execute(()->{action.run();return null;});return "SUCCESS";}
    catch(RecruitmentFailure failure){return failure.code().name();}
  }
  List<String> race(Runnable first,Runnable second) throws Exception {
    var latch=new CountDownLatch(1);
    try(var pool=Executors.newFixedThreadPool(2)) {
      var a=pool.submit(()->{latch.await();return attempt(first);});var b=pool.submit(()->{latch.await();return attempt(second);});
      latch.countDown();return List.of(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
    }
  }
  @Test void racesPreserveManualClosureCancellationAndCapacity() throws Exception {
    String path=fixture();UUID id=UUID.fromString(path.substring(path.lastIndexOf('/')+1));
    UUID owner=jdbc.queryForObject("select id from accounts where login_id='manage_owner'",UUID.class),player=jdbc.queryForObject("select id from accounts where login_id='manage_player'",UUID.class);
    assertEquals(List.of("SUCCESS","SUCCESS"),race(()->manage.cancel(id,owner),()->manage.updateMeetingInfo(id,owner,"new")).stream().map(value->value.equals("RECRUITMENT_CANCELLED")?"SUCCESS":value).toList());
    assertTrue(jdbc.queryForObject("select cancelled from recruitments",Boolean.class));
    jdbc.update("update recruitments set cancelled=false,manually_closed=true");
    var results=race(()->manage.reopen(id,owner),()->join.execute(id,player));assertEquals("SUCCESS",results.getFirst());assertTrue(List.of("SUCCESS","RECRUITMENT_CLOSED").contains(results.getLast()));
    if(results.getLast().equals("RECRUITMENT_CLOSED"))transactions.execute(()->{join.execute(id,player);return null;});
    assertEquals(List.of("SUCCESS","SUCCESS"),race(()->cancel.execute(id,player),()->manage.close(id,owner)));
    assertTrue(jdbc.queryForObject("select manually_closed from recruitments",Boolean.class));
    assertEquals(0,jdbc.queryForObject("select count(*) from participations",Integer.class));
  }
  @Test void managementAndCancellationRecheckClockAfterParentLockWait() throws Exception {
    String path=fixture();UUID id=UUID.fromString(path.substring(path.lastIndexOf('/')+1));
    UUID owner=jdbc.queryForObject("select id from accounts where login_id='manage_owner'",UUID.class),player=jdbc.queryForObject("select id from accounts where login_id='manage_player'",UUID.class);
    jdbc.update("insert into participations values (?,?,?)",id,player,Timestamp.from(clock.instant()));
    for(Runnable action:List.<Runnable>of(()->manage.close(id,owner),()->cancel.execute(id,player))) {
      clock.at(Instant.parse("2026-10-10T01:00:00Z"));
      try(var connection=dataSource.getConnection();var pool=Executors.newSingleThreadExecutor()) {
        connection.setAutoCommit(false);
        try(var statement=connection.prepareStatement("select id from recruitments where id=? for update")){statement.setObject(1,id);statement.executeQuery().close();}
        var result=pool.submit(()->attempt(action));
        try {
          long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);boolean waiting=false;
          while(System.nanoTime()<deadline){waiting=Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like 'select * from recruitments%')",Boolean.class));if(waiting)break;Thread.sleep(20);}
          assertTrue(waiting);clock.at(Instant.parse("2026-10-10T02:00:00Z"));
        } finally{connection.rollback();}
        assertEquals("RECRUITMENT_STARTED",result.get(10,TimeUnit.SECONDS));
      }
    }
    assertFalse(jdbc.queryForObject("select manually_closed from recruitments",Boolean.class));assertEquals(1,jdbc.queryForObject("select count(*) from participations",Integer.class));
  }
  String fixture() throws Exception {
    register("manage_owner");register("manage_player");
    var response=send("/api/recruitments",Map.of("game","VALORANT","title","募集","description","本文","startsAt","2026-10-10T02:00:00Z","capacity",1),csrf(),login("manage_owner")).andExpect(status().isCreated()).andReturn();
    return "/api/recruitments/"+mapper.readTree(response.getResponse().getContentAsString()).get("id").asString();
  }
  @Test void fullCanCloseAndCancellationNeverReopensManualClose() throws Exception {
    String path=fixture();var owner=login("manage_owner");var player=login("manage_player");
    send(path+"/reopen",null,csrf(),owner).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_MANUALLY_CLOSED"));
    send(path+"/participations/me",null,csrf(),player).andExpect(status().isCreated());
    send(path+"/close",null,csrf(),owner).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("MANUALLY_CLOSED"));
    send(path+"/close",null,csrf(),owner).andExpect(status().isOk());
    send(path+"/reopen",null,csrf(),owner).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_FULL"));
    send(path+"/participations/me/cancel",null,csrf(),player).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("MANUALLY_CLOSED"));
    send(path+"/reopen",null,csrf(),owner).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("OPEN"));
  }
  @Test void ownerOnlyUpdatesAndCancellationPreservesHistoryButRevokesPrivateRead() throws Exception {
    String path=fixture();var owner=login("manage_owner");var player=login("manage_player");
    for(String action:List.of("close","reopen","cancel"))send(path+"/"+action,null,csrf(),player).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_OWNER"));
    send(path+"/meeting-info",Map.of("text","秘密"),csrf(),player).andExpect(status().isForbidden());
    send(path+"/meeting-info",Map.of("text","秘密\n"+"😀".repeat(997)),csrf(),owner).andExpect(status().isOk()).andExpect(jsonPath("$.registered").value(true));
    send(path+"/meeting-info",Map.of("text","a".repeat(1001)),csrf(),owner).andExpect(status().isBadRequest());
    send(path+"/meeting-info",Map.of(),csrf(),owner).andExpect(status().isBadRequest());
    send(path+"/meeting-info",Map.of("text","　\n"),csrf(),owner).andExpect(status().isOk()).andExpect(jsonPath("$.registered").value(false)).andExpect(jsonPath("$.text").value(""));
    send(path+"/participations/me",null,csrf(),player).andExpect(status().isCreated());
    send(path+"/cancel",null,csrf(),owner).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED")).andExpect(jsonPath("$.participantCount").value(1));
    for(String action:List.of("close","reopen","cancel"))send(path+"/"+action,null,csrf(),owner).andExpect(status().isConflict());
    send(path+"/meeting-info",Map.of("text","更新"),csrf(),owner).andExpect(status().isConflict());
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isForbidden());
    mvc.perform(get(path+"/meeting-info").cookie(owner)).andExpect(status().isOk());
  }
  @Test void exactlyAtStartAllManagementIsRejected() throws Exception {
    String path=fixture();clock.at(Instant.parse("2026-10-10T02:00:00Z"));var owner=login("manage_owner");
    for(String action:List.of("close","reopen","cancel"))send(path+"/"+action,null,csrf(),owner).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_STARTED"));
    send(path+"/meeting-info",Map.of("text","更新"),csrf(),owner).andExpect(status().isConflict());
  }
}
