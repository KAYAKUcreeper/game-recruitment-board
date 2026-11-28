package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import com.gamerecruitment.account.ApiTestSupport;
import com.gamerecruitment.recruitment.application.*;
import com.gamerecruitment.recruitment.application.port.RecruitmentQueries;
import com.gamerecruitment.recruitment.adapter.persistence.TransactionalRecruitmentCommands;
import com.gamerecruitment.recruitment.domain.Game;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import javax.sql.DataSource;

class ConcurrentParticipationTest extends ApiTestSupport {
  @Autowired TransactionalRecruitmentCommands transactions;
  @Autowired CreateRecruitment create;
  @Autowired JoinRecruitment join;
  @Autowired RecruitmentQueries queries;
  @Autowired DataSource dataSource;
  UUID account(int number) {
    UUID id=UUID.randomUUID();
    jdbc.update("insert into accounts values (?,?,?,?,?)",id,"parallel_"+number,"同じ表示名","unused-hash",Timestamp.from(clock.instant()));
    return id;
  }
  UUID recruitment() {
    return transactions.execute(() -> create.execute(account(0),Game.VALORANT,"title","body",OffsetDateTime.parse("2026-10-10T11:00:00+09:00"),1,"")).id();
  }
  String attempt(UUID id,UUID player) {
    try { transactions.execute(() -> {join.execute(id,player);return null;}); return "SUCCESS"; }
    catch(RecruitmentFailure failure) {return failure.code().name();}
  }
  void race(boolean samePerson) throws Exception {
    UUID id=recruitment(); List<UUID> players=new ArrayList<>();
    for(int n=1;n<=10;n++) players.add(account(n));
    var start=new CountDownLatch(1);
    try(var pool=Executors.newFixedThreadPool(10)) {
      List<Future<String>> results=new ArrayList<>();
      for(UUID player:players) results.add(pool.submit(() -> {start.await();return attempt(id,samePerson?players.getFirst():player);}));
      start.countDown(); List<String> outcomes=new ArrayList<>();
      for(var result:results) outcomes.add(result.get(15,TimeUnit.SECONDS));
      assertEquals(1,Collections.frequency(outcomes,"SUCCESS"));
      assertEquals(9,Collections.frequency(outcomes,samePerson?"ALREADY_PARTICIPATING":"RECRUITMENT_FULL"));
    }
    var detail=queries.publicRecruitment(id,clock.instant()).orElseThrow();
    assertEquals(1,detail.participantCount()); assertEquals(1,detail.participants().size());
    assertEquals(1,jdbc.queryForObject("select count(*) from participations",Integer.class));
  }
  @Test void tenPeopleCompeteForOnePlace() throws Exception {race(false);}
  @Test void samePersonCreatesOnlyOneParticipation() throws Exception {race(true);}
  @Test void lockWaitUsesTheTimeAfterTheWait() throws Exception {
    UUID id=recruitment();UUID player=account(1);
    try(var connection=dataSource.getConnection();var pool=Executors.newSingleThreadExecutor()) {
      connection.setAutoCommit(false);
      try(var statement=connection.prepareStatement("select id from recruitments where id=? for update")) {
        statement.setObject(1,id);statement.executeQuery().close();
      }
      var result=pool.submit(() -> attempt(id,player));
      try {
        long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
        boolean waiting=false;
        while(System.nanoTime()<limit) {
          waiting=Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query like 'select * from recruitments%')",Boolean.class));
          if(waiting)break;
          Thread.sleep(20);
        }
        assertTrue(waiting,"request must actually be waiting for the parent lock");
        clock.at(OffsetDateTime.parse("2026-10-10T11:00:00+09:00").toInstant());
      } finally {connection.rollback();}
      assertEquals("RECRUITMENT_STARTED",result.get(10,TimeUnit.SECONDS));
    }
    assertEquals(0,jdbc.queryForObject("select count(*) from participations",Integer.class));
  }
}
