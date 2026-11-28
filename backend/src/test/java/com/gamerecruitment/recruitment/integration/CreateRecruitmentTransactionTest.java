package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.*;
import javax.sql.DataSource;

class CreateRecruitmentTransactionTest extends ApiTestSupport {
  @MockitoSpyBean PlatformTransactionManager manager;
  @Autowired DataSource dataSource;
  private Map<String, Object> input() {
    return Map.of("game", "VALORANT", "title", "title", "description", "body", "startsAt", "2026-10-10T11:00:00+09:00", "capacity", 1);
  }
  @Test void commitFailureReturns503AndLeavesNoRecruitment() throws Exception {
    register("commit_owner"); var token = login("commit_owner"); var csrf = csrf();
    doAnswer(invocation -> {
      manager.rollback(invocation.getArgument(0));
      throw new TransactionSystemException("simulated commit failure");
    }).when(manager).commit(any());
    send("/api/recruitments", input(), csrf, token).andExpect(status().isServiceUnavailable());
    assertEquals(0, jdbc.queryForObject("select count(*) from recruitments", Integer.class));
  }
  @Test void separateConnectionsAndReloginPreserveTheAuthenticatedOwner() throws Exception {
    register("persist_owner"); register("same_name_player");
    var owner = jdbc.queryForObject("select id from accounts where login_id='persist_owner'", UUID.class);
    var token = login("persist_owner");
    var response = send("/api/recruitments", input(), csrf(), token).andExpect(status().isCreated())
        .andExpect(jsonPath("$.organizer.id").value(owner.toString())).andReturn().getResponse();
    try (var connection = dataSource.getConnection(); var statement = connection.prepareStatement("select organizer_id from recruitments")) {
      try (var rows = statement.executeQuery()) { assertTrue(rows.next()); assertEquals(owner, rows.getObject(1, UUID.class)); }
    }
    send("/api/auth/logout", null, csrf(), token).andExpect(status().isNoContent());
    var secondToken = login("persist_owner");
    mvc.perform(get(response.getHeader("Location")).cookie(secondToken)).andExpect(status().isOk())
        .andExpect(jsonPath("$.organizer.id").value(owner.toString()));
  }
}
