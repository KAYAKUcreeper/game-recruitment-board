package com.gamerecruitment.configuration;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@Profile("production")
public class ProductionScreenController {
  @GetMapping({"/", "/login", "/register", "/mypage", "/recruitments/new", "/recruitments/{id}"})
  public String screen() {
    return "forward:/index.html";
  }
}
