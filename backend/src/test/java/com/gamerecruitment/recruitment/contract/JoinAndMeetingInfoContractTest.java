package com.gamerecruitment.recruitment.contract;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class JoinAndMeetingInfoContractTest extends ApiTestSupport {
  private String fixture(String meeting) throws Exception {
    register("join_owner"); register("join_player"); register("join_outsider");
    var result = send("/api/recruitments", Map.of("game","VALORANT", "title","募集", "description","本文", "startsAt","2026-10-10T11:00:00+09:00", "capacity",1,"meetingInfo",meeting), csrf(), login("join_owner"))
        .andExpect(status().isCreated()).andReturn();
    return "/api/recruitments/" + mapper.readTree(result.getResponse().getContentAsString()).get("id").asString();
  }
  @Test void joinGrantsPrivateAccessAndDuplicateOrOwnerCannotJoin() throws Exception {
    String path = fixture("秘密の合流先");
    var owner = login("join_owner"); var player = login("join_player");
    send(path+"/participations/me", null, csrf(), owner).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWN_RECRUITMENT"));
    send(path+"/participations/me", null, csrf(), player).andExpect(status().isCreated())
        .andExpect(jsonPath("$.participantCount").value(1)).andExpect(jsonPath("$.state").value("FULL"))
        .andExpect(jsonPath("$.meetingInfo").doesNotExist());
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isOk())
        .andExpect(header().string("Cache-Control","no-store"))
        .andExpect(jsonPath("$.registered").value(true)).andExpect(jsonPath("$.text").value("秘密の合流先"));
    send(path+"/participations/me", null, csrf(), player).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PARTICIPATING"));
    send(path+"/participations/me", null, csrf(), login("join_outsider")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_FULL"));
    mvc.perform(get(path)).andExpect(jsonPath("$.participants.length()").value(1)).andExpect(jsonPath("$.meetingInfo").doesNotExist());
  }
  @Test void privateReadsRequireMembershipAndEmptyTextIsUnregistered() throws Exception {
    String path = fixture(""); Cookie player = login("join_player");
    mvc.perform(get(path+"/meeting-info")).andExpect(status().isUnauthorized());
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isForbidden());
    send(path+"/participations/me", null, csrf()).andExpect(status().isUnauthorized());
    send(path+"/participations/me", null, csrf(), player).andExpect(status().isCreated());
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isOk())
        .andExpect(jsonPath("$.registered").value(false)).andExpect(jsonPath("$.text").value(""));
    mvc.perform(get("/api/recruitments/"+UUID.randomUUID()+"/meeting-info").cookie(player)).andExpect(status().isNotFound());
  }
  @Test void closedCancelledAndStartedRefuseJoinAndRestrictPrivateReads() throws Exception {
    String path = fixture("秘密"); var player = login("join_player"); var owner = login("join_owner");
    jdbc.update("update recruitments set manually_closed=true");
    send(path+"/participations/me", null, csrf(), player).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_CLOSED"));
    jdbc.update("update recruitments set manually_closed=false");
    send(path+"/participations/me", null, csrf(), player).andExpect(status().isCreated());
    jdbc.update("update recruitments set cancelled=true");
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isForbidden());
    mvc.perform(get(path+"/meeting-info").cookie(owner)).andExpect(status().isOk());
    send(path+"/participations/me",null,csrf(),login("join_outsider")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_CANCELLED"));
    jdbc.update("update recruitments set cancelled=false");
    clock.at(Instant.parse("2026-10-10T02:00:00Z"));
    // Refresh tokens after moving the clock to avoid testing auth expiry here.
    player=login("join_player"); owner=login("join_owner");
    mvc.perform(get(path+"/meeting-info").cookie(player)).andExpect(status().isForbidden());
    mvc.perform(get(path+"/meeting-info").cookie(owner)).andExpect(status().isOk());
    send(path+"/participations/me",null,csrf(),login("join_outsider")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RECRUITMENT_STARTED"));
  }
}
