package com.gamerecruitment.configuration;

import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** Only the production image contains the built React application. */
@Configuration
@Profile("production")
public class ProductionWebConfiguration {
  @Bean
  @Order(1)
  SecurityFilterChain screens(HttpSecurity http) throws Exception {
    return http.securityMatcher("/", "/index.html", "/assets/**", "/favicon.ico",
        "/login", "/register", "/mypage", "/recruitments/new", "/recruitments/{id}")
      .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
      .requestCache(c -> c.disable()).formLogin(c -> c.disable())
      .httpBasic(c -> c.disable()).logout(c -> c.disable())
      .authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.GET, "/**").permitAll().anyRequest().denyAll())
      .build();
  }
}
