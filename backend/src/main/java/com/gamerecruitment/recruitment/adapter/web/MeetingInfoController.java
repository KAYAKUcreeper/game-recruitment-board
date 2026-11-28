package com.gamerecruitment.recruitment.adapter.web;

import com.gamerecruitment.recruitment.adapter.web.generated.api.MeetingInfoApi;
import com.gamerecruitment.recruitment.adapter.web.generated.model.*;
import com.gamerecruitment.recruitment.adapter.persistence.TransactionalRecruitmentCommands;
import com.gamerecruitment.recruitment.application.GetMeetingInfo;
import com.gamerecruitment.recruitment.application.ManageRecruitment;
import com.gamerecruitment.recruitment.application.RecruitmentFailure;
import com.gamerecruitment.account.adapter.security.CurrentAccountAuthenticator;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class MeetingInfoController implements MeetingInfoApi {
  private final TransactionalRecruitmentCommands transactions;
  private final GetMeetingInfo meeting;
  private final ManageRecruitment manage;
  private final jakarta.servlet.http.HttpServletRequest request;
  public MeetingInfoController(TransactionalRecruitmentCommands transactions, GetMeetingInfo meeting, ManageRecruitment manage,
      jakarta.servlet.http.HttpServletRequest request) {
    this.transactions=transactions;this.meeting=meeting;this.request=request;
    this.manage=manage;
  }
  public ResponseEntity<MeetingInfo> getMeetingInfo(UUID recruitmentId) {
    var current=(CurrentAccountAuthenticator.Current)request.getAttribute("currentAccount");
    String text=transactions.execute(() -> meeting.execute(recruitmentId,current.account().id()));
    return ResponseEntity.ok(new MeetingInfo(!text.isEmpty(),text));
  }
  public ResponseEntity<MeetingInfo> updateMeetingInfo(UUID recruitmentId,MeetingInfoRequest input) {
    if(input.getText()==null)throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR,java.util.List.of("text"));
    var current=(CurrentAccountAuthenticator.Current)request.getAttribute("currentAccount");
    try {
      String text=transactions.execute(() -> {
        manage.updateMeetingInfo(recruitmentId,current.account().id(),input.getText());
        return meeting.execute(recruitmentId,current.account().id());
      });
      return ResponseEntity.ok(new MeetingInfo(!text.isEmpty(),text));
    } catch(IllegalArgumentException exception) {
      throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR,java.util.List.of("text"));
    }
  }
}
