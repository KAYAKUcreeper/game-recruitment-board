package com.gamerecruitment.recruitment.contract;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import com.gamerecruitment.recruitment.adapter.persistence.JdbcRecruitmentRepository;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

class CreateRecruitmentContractTest extends ApiTestSupport {
  @MockitoSpyBean JdbcRecruitmentRepository repository;

  @Test void editingAndDeletingRecruitmentsAreNotSupported() throws Exception {
    register("create_owner"); var token = login("create_owner");
    for (var method : List.of(org.springframework.http.HttpMethod.PUT, org.springframework.http.HttpMethod.PATCH, org.springframework.http.HttpMethod.DELETE)) {
      var csrf = csrf();
      mvc.perform(request(method, "/api/recruitments/" + UUID.randomUUID())
          .cookie(token, csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
          .andExpect(status().isMethodNotAllowed()).andExpect(header().exists("Allow"));
    }
  }

  @Test void authenticationCsrfMediaTypeAndDatabaseFailuresDoNotSave() throws Exception {
    send("/api/recruitments", input(), csrf()).andExpect(status().isUnauthorized());
    register("create_owner"); var token = login("create_owner");
    mvc.perform(post("/api/recruitments").cookie(token).contentType("application/json").content(mapper.writeValueAsString(input())))
        .andExpect(status().isForbidden());
    var csrf = csrf();
    mvc.perform(post("/api/recruitments").cookie(token, csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
        .contentType("text/plain").content("body")).andExpect(status().isUnsupportedMediaType());
    doThrow(new org.springframework.dao.DataAccessResourceFailureException("test failure")).when(repository).insert(any());
    send("/api/recruitments", input(), csrf(), token).andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    assertEquals(0, jdbc.queryForObject("select count(*) from recruitments", Integer.class));
  }

  @Test void textBoundariesAndBlankMeetingInfoAreValidated() throws Exception {
    register("create_owner"); var token = login("create_owner");
    for (int capacity : new int[] {1, 9}) {
      var body = input(); body.put("capacity", capacity); body.put("title", "😀".repeat(100));
      body.put("description", "文".repeat(2000)); body.put("meetingInfo", "a".repeat(1000));
      send("/api/recruitments", body, csrf(), token).andExpect(status().isCreated());
    }
    for (String field : List.of("title", "description", "meetingInfo")) {
      var body = input(); body.put(field, "x".repeat(switch(field) {case "title" -> 101; case "description" -> 2001; default -> 1001;}));
      send("/api/recruitments", body, csrf(), token).andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.fields[0]").value(field));
    }
    var body = input(); body.put("meetingInfo", "\u3000\n");
    send("/api/recruitments", body, csrf(), token).andExpect(status().isCreated());
    assertEquals(1, jdbc.queryForObject("select count(*) from recruitments where meeting_info=''", Integer.class));
  }
  private Map<String, Object> input() {
    return new HashMap<>(Map.of("game", "VALORANT", "title", " 募集😀 ", "description", "本文\n二行目",
        "startsAt", "2026-10-10T11:00:00+09:00", "capacity", 9, "meetingInfo", "private"));
  }
  @Test void createsUsingAuthenticatedOwnerAndKeepsMeetingPrivate() throws Exception {
    register("create_owner"); var token = login("create_owner");
    var response = send("/api/recruitments", input(), csrf(), token)
        .andExpect(status().isCreated()).andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.participantCount").value(0))
        .andExpect(jsonPath("$.description").value("本文\n二行目"))
        .andExpect(jsonPath("$.meetingInfo").doesNotExist()).andReturn().getResponse();
    mvc.perform(get(response.getHeader("Location"))).andExpect(status().isOk());
    assertEquals("private", jdbc.queryForObject("select meeting_info from recruitments", String.class));
  }
  @Test void rejectsInvalidAndCoercedInputsWithoutSaving() throws Exception {
    register("create_owner"); var token = login("create_owner");
    for (Object capacity : new Object[] {0, 10, 1.5, "1", true}) {
      var body = input(); body.put("capacity", capacity);
      send("/api/recruitments", body, csrf(), token).andExpect(status().isBadRequest());
    }
    for (String start : new String[] {"2026-10-10T11:00:00", "2026-02-30T11:00:00+09:00", "2026-10-10T10:00:00+09:00", "2026-10-10T11:00:01+09:00"}) {
      var body = input(); body.put("startsAt", start);
      send("/api/recruitments", body, csrf(), token).andExpect(status().isBadRequest());
    }
    for (String field : new String[] {"game", "title", "description", "startsAt", "capacity"}) {
      var body = input(); body.remove(field);
      send("/api/recruitments", body, csrf(), token).andExpect(status().isBadRequest());
    }
    var body = input(); body.put("organizerId", UUID.randomUUID());
    send("/api/recruitments", body, csrf(), token).andExpect(status().isBadRequest());
    body = input(); body.put("title", " ");
    send("/api/recruitments", body, csrf(), token).andExpect(status().isBadRequest());
    assertEquals(0, jdbc.queryForObject("select count(*) from recruitments", Integer.class));
  }
}
