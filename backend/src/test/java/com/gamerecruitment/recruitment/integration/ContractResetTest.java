package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.sql.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import com.gamerecruitment.account.ApiTestSupport;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ContractResetTest extends ApiTestSupport {
  @Test void normalApiOffersNoResetOrUserDeletionAndGamesRemainAvailable() throws Exception {
    register("reset_api_owner");var owner=login("reset_api_owner");var csrf=csrf();
    mvc.perform(delete("/api/accounts/me").cookie(owner,csrf.cookie()).header("X-XSRF-TOKEN",csrf.token())).andExpect(status().is4xxClientError());
    send("/api/test/reset",null,csrf,owner).andExpect(status().is4xxClientError());
    mvc.perform(delete("/api/recruitments/"+UUID.randomUUID()).cookie(owner,csrf.cookie()).header("X-XSRF-TOKEN",csrf.token())).andExpect(status().isMethodNotAllowed());
    assertEquals(1,jdbc.queryForObject("select count(*) from accounts",Integer.class));
    mvc.perform(get("/api/games")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(3));
    for(String feature:java.util.List.of("auth","game-recruitment"))assertFalse(Files.readString(Path.of("../schema/"+feature+"/openapi.yaml")).contains("\n    delete:"));
  }
  @Test void guardedResetIsRepeatableAndPreservesTheFixedGameDefinition() throws Exception {
    String reset=Files.readString(Path.of("src/test/resources/fixtures/reset_contract.sql"));
    try(var db=new PostgreSQLContainer("postgres:18.4").withDatabaseName("game_recruitment_contract")) {
      db.start();Flyway.configure().dataSource(db.getJdbcUrl(),db.getUsername(),db.getPassword()).load().migrate();
      try(var connection=DriverManager.getConnection(db.getJdbcUrl(),db.getUsername(),db.getPassword());var sql=connection.createStatement()) {
        for(int repeat=0;repeat<2;repeat++) {
          UUID owner=UUID.randomUUID(),player=UUID.randomUUID(),recruitment=UUID.randomUUID();
          sql.execute("insert into accounts values ('"+owner+"','repeat_owner','owner','unused',now()),('"+player+"','repeat_player','player','unused',now())");
          sql.execute("insert into recruitments (id,organizer_id,game,title,description,starts_at,capacity,created_at) values ('"+recruitment+"','"+owner+"','VALORANT','title','body',date_trunc('minute',now())+interval '1 day',1,now())");
          sql.execute("insert into participations values ('"+recruitment+"','"+player+"',now())");
          sql.execute("insert into revoked_tokens values ('"+UUID.randomUUID()+"',now()+interval '1 hour',now())");
          sql.execute(reset);
          for(String table:java.util.List.of("accounts","revoked_tokens","recruitments","participations"))try(var rows=sql.executeQuery("select count(*) from "+table)){rows.next();assertEquals(0,rows.getInt(1));}
          try(var rows=sql.executeQuery("select count(*) from games")){rows.next();assertEquals(3,rows.getInt(1));}
        }
        sql.execute("create database reset_guard_fixture");
      }
      String other=db.getJdbcUrl().replace("/game_recruitment_contract","/reset_guard_fixture");
      try(var connection=DriverManager.getConnection(other,db.getUsername(),db.getPassword());var sql=connection.createStatement()) {
        var failure=assertThrows(SQLException.class,()->sql.execute(reset));assertTrue(failure.getMessage().contains("Reset is permitted only"));
      }
    }
  }
}
