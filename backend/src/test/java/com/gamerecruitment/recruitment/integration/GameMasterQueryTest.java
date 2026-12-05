package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import com.gamerecruitment.recruitment.application.port.RecruitmentQueries;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class GameMasterQueryTest extends ApiTestSupport {
  @Autowired RecruitmentQueries queries;
  @Autowired PlatformTransactionManager manager;

  @Test void publicGamesReadMasterOrderAndRetainTheExistingContract() {
    new TransactionTemplate(manager).execute(status->{
      try {
        jdbc.update("update games set sort_order=sort_order+10");
        jdbc.update("update games set sort_order=case code when 'OVERWATCH' then 1 when 'VALORANT' then 2 else 3 end");
        mvc.perform(get("/api/games")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
          .andExpect(jsonPath("$.items.length()").value(3))
          .andExpect(jsonPath("$.items[0].code").value("OVERWATCH")).andExpect(jsonPath("$.items[0].name").value("Overwatch"))
          .andExpect(jsonPath("$.items[1].code").value("VALORANT"));
      } catch(Exception exception){throw new RuntimeException(exception);}
      finally{status.setRollbackOnly();}
      return null;
    });
  }

  @Test void innerQueryReadsTheDisplayNameFromTheDatabase() {
    new TransactionTemplate(manager).execute(status->{
      try {
        jdbc.update("update games set display_name='VALORANT表示名' where code='VALORANT'");
        assertEquals("VALORANT表示名",queries.games().getFirst().name());
      } finally {status.setRollbackOnly();}
      return null;
    });
  }
}
