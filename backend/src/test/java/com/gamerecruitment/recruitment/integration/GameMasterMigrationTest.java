package com.gamerecruitment.recruitment.integration;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

class GameMasterMigrationTest {
  @Test void upgradesV4WithoutLosingRecruitmentsOrParticipantsAndEnforcesReferences() throws Exception {
    try(var db=new PostgreSQLContainer("postgres:18.4")) {
      db.start();
      Flyway.configure().dataSource(db.getJdbcUrl(),db.getUsername(),db.getPassword()).target("4").load().migrate();
      UUID owner=UUID.randomUUID(),player=UUID.randomUUID(),recruitment=UUID.randomUUID();
      try(var connection=DriverManager.getConnection(db.getJdbcUrl(),db.getUsername(),db.getPassword());var sql=connection.createStatement()) {
        sql.execute("insert into accounts values ('"+owner+"','master_owner','募集者','unused',now()),('"+player+"','master_player','参加者','unused',now())");
        sql.execute("insert into recruitments (id,organizer_id,game,title,description,starts_at,capacity,meeting_info,created_at) values ('"+recruitment+"','"+owner+"','VALORANT','移行前の募集','本文',date_trunc('minute',now())+interval '1 day',4,'合流先',now())");
        sql.execute("insert into participations values ('"+recruitment+"','"+player+"',now())");
        Flyway.configure().dataSource(db.getJdbcUrl(),db.getUsername(),db.getPassword()).load().migrate();
        try(var rows=sql.executeQuery("select count(*) from games")){rows.next();assertEquals(3,rows.getInt(1));}
        try(var rows=sql.executeQuery("select r.title,r.meeting_info,p.account_id from recruitments r join participations p on p.recruitment_id=r.id where r.id='"+recruitment+"'")) {
          assertTrue(rows.next());assertEquals("移行前の募集",rows.getString(1));assertEquals("合流先",rows.getString(2));assertEquals(player,rows.getObject(3,UUID.class));assertFalse(rows.next());
        }
        var invalid=assertThrows(SQLException.class,()->sql.execute("insert into recruitments (id,organizer_id,game,title,description,starts_at,capacity,created_at) values ('"+UUID.randomUUID()+"','"+owner+"','UNKNOWN','title','body',now(),1,now())"));
        assertEquals("23503",invalid.getSQLState(),"unknown codes must be rejected by the foreign key");
        var deletion=assertThrows(SQLException.class,()->sql.execute("delete from games where code='VALORANT'"));
        assertEquals("23001",deletion.getSQLState(),"ON DELETE RESTRICT must prevent deleting an in-use game");
        try(var rows=sql.executeQuery("select count(*) from recruitments")){rows.next();assertEquals(1,rows.getInt(1));}
      }
    }
  }
}
