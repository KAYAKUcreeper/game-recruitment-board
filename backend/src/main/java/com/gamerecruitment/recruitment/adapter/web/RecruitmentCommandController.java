package com.gamerecruitment.recruitment.adapter.web;

import com.gamerecruitment.recruitment.adapter.persistence.TransactionalRecruitmentCommands;
import com.gamerecruitment.recruitment.adapter.web.generated.model.CreateRecruitmentRequest;
import com.gamerecruitment.recruitment.application.*;
import com.gamerecruitment.recruitment.domain.Game;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import com.gamerecruitment.recruitment.adapter.web.generated.api.ParticipationApi;
import com.gamerecruitment.recruitment.adapter.web.generated.model.RecruitmentDetail;
import com.gamerecruitment.recruitment.application.port.RecruitmentQueries;
import java.time.Clock;

@RestController
@RequestMapping("/api")
public class RecruitmentCommandController implements ParticipationApi {
  private final TransactionalRecruitmentCommands transactions;
  private final CreateRecruitment create;
  private final JoinRecruitment join;
  private final RecruitmentQueries queries;
  private final Clock clock;
  private final jakarta.servlet.http.HttpServletRequest servletRequest;

  public RecruitmentCommandController(TransactionalRecruitmentCommands transactions, CreateRecruitment create,
      JoinRecruitment join, RecruitmentQueries queries, Clock clock, jakarta.servlet.http.HttpServletRequest servletRequest) {
    this.transactions = transactions;
    this.create = create;
    this.join=join; this.queries=queries; this.clock=clock; this.servletRequest=servletRequest;
  }

  public ResponseEntity<RecruitmentDetail> joinRecruitment(UUID recruitmentId) {
    var current=(com.gamerecruitment.account.adapter.security.CurrentAccountAuthenticator.Current)servletRequest.getAttribute("currentAccount");
    transactions.execute(() -> {join.execute(recruitmentId,current.account().id());return null;});
    var result=queries.publicRecruitment(recruitmentId,clock.instant())
        .orElseThrow(() -> new RecruitmentFailure(RecruitmentFailure.Code.RECRUITMENT_NOT_FOUND));
    return ResponseEntity.status(201).body(PublicRecruitmentController.detail(result));
  }

  public ResponseEntity<RecruitmentDetail> cancelParticipation(UUID recruitmentId) {
    throw new UnsupportedOperationException("Implemented with US4");
  }

  public UUID create(CreateRecruitmentRequest request, UUID owner) {
    for (var field : List.of("game", "title", "description", "startsAt", "capacity")) {
      Object value = switch (field) {
        case "game" -> request.getGame(); case "title" -> request.getTitle();
        case "description" -> request.getDescription(); case "startsAt" -> request.getStartsAt();
        default -> request.getCapacity();
      };
      if (value == null) throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR, List.of(field));
    }
    try {
      return transactions.execute(() -> create.execute(owner, Game.valueOf(request.getGame().name()),
          request.getTitle(), request.getDescription(), request.getStartsAt(), request.getCapacity(), request.getMeetingInfo())).id();
    } catch (IllegalArgumentException exception) {
      throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR, List.of(exception.getMessage()));
    }
  }
}
