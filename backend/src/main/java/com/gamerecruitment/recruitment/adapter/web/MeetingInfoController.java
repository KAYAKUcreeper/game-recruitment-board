package com.gamerecruitment.recruitment.adapter.web;

import com.gamerecruitment.recruitment.adapter.web.generated.api.MeetingInfoApi;
import com.gamerecruitment.recruitment.adapter.web.generated.model.*;
import com.gamerecruitment.recruitment.adapter.persistence.TransactionalRecruitmentCommands;
import com.gamerecruitment.recruitment.application.GetMeetingInfo;
import com.gamerecruitment.account.adapter.security.CurrentAccountAuthenticator;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class MeetingInfoController implements MeetingInfoApi {
  private final TransactionalRecruitmentCommands transactions;
  private final GetMeetingInfo meeting;
  private final jakarta.servlet.http.HttpServletRequest request;
  public MeetingInfoController(TransactionalRecruitmentCommands transactions, GetMeetingInfo meeting,
      jakarta.servlet.http.HttpServletRequest request) {
    this.transactions=transactions;this.meeting=meeting;this.request=request;
  }
  public ResponseEntity<MeetingInfo> getMeetingInfo(UUID recruitmentId) {
    var current=(CurrentAccountAuthenticator.Current)request.getAttribute("currentAccount");
    String text=transactions.execute(() -> meeting.execute(recruitmentId,current.account().id()));
    return ResponseEntity.ok(new MeetingInfo(!text.isEmpty(),text));
  }
  public ResponseEntity<MeetingInfo> updateMeetingInfo(UUID recruitmentId,MeetingInfoRequest input) {
    throw new UnsupportedOperationException("Implemented with US5");
  }
}
