package com.gamerecruitment.configuration;

import com.gamerecruitment.account.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles(value="production", inheritProfiles=false)
@TestPropertySource(properties="app.allowed-origin=https://board.example")
class ProductionWebTest extends ApiTestSupport {
  @Test void knownScreensAreAvailableWithoutAuthentication() throws Exception {
    for (String path : new String[]{"/", "/login", "/register", "/mypage", "/recruitments/new", "/recruitments/123"}) {
      mvc.perform(get(path)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }
    mvc.perform(get("/index.html")).andExpect(status().isOk())
      .andExpect(content().string(org.hamcrest.Matchers.containsString("production-test-shell")));
  }
  @Test void publicApiAndProtectedApiRetainTheirRules() throws Exception {
    mvc.perform(get("/api/games")).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
    mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/recruitments")).andExpect(status().isForbidden());
    var unknown=mvc.perform(get("/api/not-a-screen")).andReturn().getResponse();
    assertTrue(unknown.getStatus()>=400);
    org.junit.jupiter.api.Assertions.assertNull(unknown.getForwardedUrl());
  }
  @Test void screenPostIsRejected() throws Exception {
    mvc.perform(post("/login")).andExpect(status().isForbidden());
  }
  @Test void secureCookiesAndOriginChecksAreEnabled() throws Exception {
    register("production_test");
    assertTrue(login("production_test").getSecure());
    var csrf=csrf();
    mvc.perform(post("/api/auth/logout").header("Origin","https://other.example")
      .cookie(csrf.cookie()).header("X-XSRF-TOKEN",csrf.token()))
      .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("CSRF_INVALID"));
  }
}
