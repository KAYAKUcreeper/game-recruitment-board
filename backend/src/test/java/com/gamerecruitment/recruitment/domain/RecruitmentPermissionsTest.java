package com.gamerecruitment.recruitment.domain;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.gamerecruitment.recruitment.application.*;
import com.gamerecruitment.recruitment.application.port.RecruitmentRepository;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

class RecruitmentPermissionsTest {
  @TestFactory Stream<DynamicTest> permissionsAcrossRolesStatesAndTimeBoundaries() {
    List<DynamicTest> tests=new ArrayList<>();Instant start=Instant.parse("2026-10-10T02:00:00Z");
    for(String state:List.of("OPEN","FULL","MANUAL","CANCELLED"))for(String role:List.of("owner","participant","outsider"))for(int boundary:List.of(-1,0,1))for(String action:List.of("close","reopen","cancel","update","view")) {
      tests.add(DynamicTest.dynamicTest(state+"/"+role+"/"+boundary+"/"+action,()->{
        UUID owner=UUID.randomUUID(),actor=role.equals("owner")?owner:UUID.randomUUID(),id=UUID.randomUUID();
        var repository=mock(RecruitmentRepository.class);boolean cancelled=state.equals("CANCELLED"),manual=state.equals("MANUAL");int count=state.equals("FULL")?1:0;
        var recruitment=new Recruitment(id,owner,Game.VALORANT,"title","body",start,1,"secret",manual,cancelled,start.minusSeconds(3600));
        when(repository.lock(id)).thenReturn(Optional.of(recruitment));when(repository.lockForShare(id)).thenReturn(Optional.of(recruitment));
        when(repository.participantCount(id)).thenReturn(count);when(repository.isParticipating(id,actor)).thenReturn(role.equals("participant"));
        Clock clock=Clock.fixed(start.plusNanos(boundary),ZoneOffset.UTC);var manage=new ManageRecruitment(repository,clock);
        Runnable operation=switch(action) {
          case "close" -> ()->manage.close(id,actor);case "reopen" -> ()->manage.reopen(id,actor);case "cancel" -> ()->manage.cancel(id,actor);
          case "update" -> ()->manage.updateMeetingInfo(id,actor,"new");default -> ()->new GetMeetingInfo(repository,clock).execute(id,actor);
        };
        boolean allowed=action.equals("view")?(role.equals("owner") || (role.equals("participant") && !cancelled && boundary<0))
            :role.equals("owner") && !cancelled && boundary<0 && (!action.equals("reopen") || (manual && count<1));
        if(allowed)assertDoesNotThrow(operation::run);else assertThrows(RecruitmentFailure.class,operation::run);
      }));
    }
    return tests.stream();
  }
}
