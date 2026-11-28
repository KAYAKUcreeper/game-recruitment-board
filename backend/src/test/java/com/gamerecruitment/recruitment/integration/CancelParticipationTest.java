package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;

class CancelParticipationTest extends ApiTestSupport {
  String fixture() throws Exception {
    register("cancel_owner"); register("cancel_player"); register("cancel_other");
    var response=send("/api/recruitments",Map.of("game","VALORANT","title","募集","description","本文","startsAt","2026-10-10T02:00:00Z","capacity",1,"meetingInfo","秘密"),csrf(),login("cancel_owner")).andExpect(status().isCreated()).andReturn();
    String path="/api/recruitments/"+mapper.readTree(response.getResponse().getContentAsString()).get("id").asString();
    send(path+"/participations/me",null,csrf(),login("cancel_player")).andExpect(status().isCreated());
    return path;
  }
  @Test void cancellationReopensFullRemovesAccessAndAllowsRejoin() throws Exception {
    String path=fixture();var player=login("cancel_player");
    send(path+"/participations/me/cancel",null,csrf(),login("cancel_other")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_PARTICIPATING"));
    send(path+"/participations/me/cancel",null,csrf(),player).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("OPEN")).andExpect(jsonPath("$.participantCount").value(0));
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isForbidden());
    send(path+"/participations/me/cancel",null,csrf(),player).andExpect(status().isConflict());
    send(path+"/participations/me",null,csrf(),player).andExpect(status().isCreated());
  }
  @Test void cancellationPreservesManualAndCancelledFlagsAndRejectsStart() throws Exception {
    String path=fixture();var player=login("cancel_player");
    jdbc.update("update recruitments set manually_closed=true");
    send(path+"/participations/me/cancel",null,csrf(),player).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("MANUALLY_CLOSED"));
    jdbc.update("update recruitments set manually_closed=false");
    send(path+"/participations/me",null,csrf(),player).andExpect(status().isCreated());
    jdbc.update("update recruitments set cancelled=true");
    send(path+"/participations/me/cancel",null,csrf(),player).andExpect(status().isOk()).andExpect(jsonPath("$.state").value("CANCELLED"));
    jdbc.update("update recruitments set cancelled=false");
    send(path+"/participations/me",null,csrf(),player).andExpect(status().isCreated());
    clock.at(Instant.parse("2026-10-10T02:00:00Z"));
    send(path+"/participations/me/cancel",null,csrf(),login("cancel_player")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_STARTED"));
    assertEquals(1,jdbc.queryForObject("select count(*) from participations",Integer.class));
  }
  @Test void simultaneousCancellationDeletesOnlyOnce() throws Exception {
    String path=fixture();var player=login("cancel_player");var token=csrf();var start=new CountDownLatch(1);
    try(var pool=Executors.newFixedThreadPool(2)) {
      Callable<Integer> cancel=()->{start.await();return send(path+"/participations/me/cancel",null,token,player).andReturn().getResponse().getStatus();};
      var first=pool.submit(cancel);var second=pool.submit(cancel);start.countDown();
      var statuses=new ArrayList<>(List.of(first.get(10,TimeUnit.SECONDS),second.get(10,TimeUnit.SECONDS)));Collections.sort(statuses);
      assertEquals(List.of(200,409),statuses);
    }
    assertEquals(0,jdbc.queryForObject("select count(*) from participations",Integer.class));
  }
}
