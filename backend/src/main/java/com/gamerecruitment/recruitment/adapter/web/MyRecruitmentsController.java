package com.gamerecruitment.recruitment.adapter.web;

import com.gamerecruitment.recruitment.adapter.web.generated.api.MyRecruitmentsApi;
import com.gamerecruitment.recruitment.adapter.web.generated.model.RecruitmentPage;
import com.gamerecruitment.recruitment.application.port.RecruitmentQueries;
import com.gamerecruitment.recruitment.application.RecruitmentFailure;
import com.gamerecruitment.account.adapter.security.CurrentAccountAuthenticator;
import java.time.Clock;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class MyRecruitmentsController implements MyRecruitmentsApi {
  private final RecruitmentQueries queries;
  private final Clock clock;
  private final jakarta.servlet.http.HttpServletRequest request;
  public MyRecruitmentsController(RecruitmentQueries queries,Clock clock,jakarta.servlet.http.HttpServletRequest request) {
    this.queries=queries;this.clock=clock;this.request=request;
  }
  public ResponseEntity<RecruitmentPage> listMyRecruitments(String kind,String period,Integer page) {
    if(!List.of("created","participating").contains(kind))invalid("kind");
    if(!List.of("upcoming","past").contains(period))invalid("period");
    var actor=(CurrentAccountAuthenticator.Current)request.getAttribute("currentAccount");
    try {
      var result=queries.myRecruitments(actor.account().id(),kind.equals("created"),period.equals("upcoming"),page,clock.instant());
      return ResponseEntity.ok(new RecruitmentPage(result.items().stream().map(PublicRecruitmentController::summary).toList(),page,RecruitmentPage.PageSizeEnum.NUMBER_20,result.hasNext()));
    } catch(IllegalArgumentException exception) {throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR,List.of("page"));}
  }
  private void invalid(String field) {throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR,List.of(field));}
}
