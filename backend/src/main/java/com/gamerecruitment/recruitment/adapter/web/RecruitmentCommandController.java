package com.gamerecruitment.recruitment.adapter.web;

import com.gamerecruitment.recruitment.adapter.persistence.TransactionalRecruitmentCommands;
import com.gamerecruitment.recruitment.adapter.web.generated.model.CreateRecruitmentRequest;
import com.gamerecruitment.recruitment.application.*;
import com.gamerecruitment.recruitment.domain.Game;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class RecruitmentCommandController {
  private final TransactionalRecruitmentCommands transactions;
  private final CreateRecruitment create;

  public RecruitmentCommandController(TransactionalRecruitmentCommands transactions, CreateRecruitment create) {
    this.transactions = transactions;
    this.create = create;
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
