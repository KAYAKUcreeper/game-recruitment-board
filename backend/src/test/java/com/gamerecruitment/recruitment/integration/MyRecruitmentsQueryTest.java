package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.gamerecruitment.account.ApiTestSupport;
import com.gamerecruitment.recruitment.application.port.RecruitmentQueries;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MyRecruitmentsQueryTest extends ApiTestSupport {
  @Autowired RecruitmentQueries queries;
  UUID account(String name) throws Exception {register(name);return jdbc.queryForObject("select id from accounts where login_id=?",UUID.class,name);}
  UUID recruitment(UUID owner,Instant start,boolean cancelled,boolean closed) {
    UUID id=UUID.randomUUID();jdbc.update("insert into recruitments (id,organizer_id,game,title,description,starts_at,capacity,meeting_info,manually_closed,cancelled,created_at) values (?,?,'VALORANT','募集','本文',?,1,'秘密',?,?,?)",id,owner,Timestamp.from(start),closed,cancelled,Timestamp.from(clock.instant()));return id;
  }
  @Test void fourSectionsIncludeAllStatesButOnlyOwnCurrentMembership() throws Exception {
    UUID owner=account("mine_owner"), player=account("mine_player"), other=account("mine_other");Instant now=clock.instant();
    UUID upcoming=recruitment(owner,now.plusSeconds(3600),true,false),past=recruitment(owner,now,false,true);
    recruitment(other,now.plusSeconds(3600),false,false);
    for(UUID id:List.of(upcoming,past))jdbc.update("insert into participations values (?,?,?)",id,player,Timestamp.from(now));
    assertEquals(upcoming,queries.myRecruitments(owner,true,true,1,now).items().getFirst().id());
    assertEquals(past,queries.myRecruitments(owner,true,false,1,now).items().getFirst().id());
    assertEquals(upcoming,queries.myRecruitments(player,false,true,1,now).items().getFirst().id());
    assertEquals(past,queries.myRecruitments(player,false,false,1,now).items().getFirst().id());
    assertTrue(queries.myRecruitments(other,false,true,1,now).items().isEmpty());
    jdbc.update("delete from participations where recruitment_id=?",upcoming);
    assertTrue(queries.myRecruitments(player,false,true,1,now).items().isEmpty());
  }
  @Test void eachSectionPaginatesAndSortsDeterministically() throws Exception {
    UUID owner=account("page_owner"),player=account("page_player");Instant now=clock.instant();
    for(int n=1;n<=22;n++)for(int sign:List.of(1,-1)) {
      UUID id=recruitment(owner,now.plusSeconds(sign*n*60),false,n%2==0);
      jdbc.update("insert into participations values (?,?,?)",id,player,Timestamp.from(now));
    }
    for(boolean created:List.of(true,false))for(boolean future:List.of(true,false)) {
      UUID actor=created?owner:player;
      var first=queries.myRecruitments(actor,created,future,1,now);var second=queries.myRecruitments(actor,created,future,2,now);
      assertEquals(20,first.items().size());assertTrue(first.hasNext());assertEquals(2,second.items().size());assertFalse(second.hasNext());
      assertEquals(now.plusSeconds(future?60:-60),first.items().getFirst().startsAt());
      assertEquals(now.plusSeconds(future?1320:-1320),second.items().getLast().startsAt());
    }
  }
  @Test void apiRequiresAuthAndValidExplicitFiltersAndNeverAcceptsAccountId() throws Exception {
    UUID owner=account("api_mine");recruitment(owner,clock.instant().plusSeconds(3600),false,false);var cookie=login("api_mine");
    mvc.perform(get("/api/me/recruitments?kind=created&period=upcoming")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/me/recruitments?kind=created&period=upcoming").cookie(cookie)).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1)).andExpect(jsonPath("$.items[0].meetingInfo").doesNotExist()).andExpect(header().string("Cache-Control","no-store"));
    for(String query:List.of("kind=other&period=past","kind=created&period=other","kind=created&period=past&page=0","kind=created&period=past&page=2147483647","period=past"))mvc.perform(get("/api/me/recruitments?"+query).cookie(cookie)).andExpect(status().isBadRequest());
    send("/api/auth/logout",null,csrf(),cookie).andExpect(status().isNoContent());
    mvc.perform(get("/api/me/recruitments?kind=created&period=upcoming").cookie(login("api_mine"))).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1));
  }
}
