package com.gamerecruitment.recruitment.adapter.web;

import com.gamerecruitment.recruitment.adapter.web.generated.model.CreateRecruitmentRequest;
import com.gamerecruitment.recruitment.application.RecruitmentFailure;
import java.io.*;
import java.lang.reflect.Type;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import tools.jackson.databind.ObjectMapper;

@ControllerAdvice
public class RecruitmentRequestAdvice extends RequestBodyAdviceAdapter {
  private final ObjectMapper mapper;
  public RecruitmentRequestAdvice(ObjectMapper mapper) { this.mapper = mapper; }
  public boolean supports(MethodParameter parameter, Type type, Class<? extends HttpMessageConverter<?>> converter) {
    return type == CreateRecruitmentRequest.class;
  }
  public HttpInputMessage beforeBodyRead(HttpInputMessage message, MethodParameter parameter, Type type,
      Class<? extends HttpMessageConverter<?>> converter) throws IOException {
    byte[] bytes = message.getBody().readAllBytes();
    tools.jackson.databind.JsonNode json;
    try {
      json = mapper.readTree(bytes);
    } catch (tools.jackson.core.JacksonException exception) {
      throw new org.springframework.http.converter.HttpMessageNotReadableException(
          "Invalid recruitment JSON", exception, message);
    }
    for (String field : List.of("game", "title", "description", "startsAt", "meetingInfo")) {
      var value = json.get(field);
      if (value != null && !value.isString()) invalid(field);
    }
    var capacity = json.get("capacity");
    if (capacity != null && !capacity.isIntegralNumber()) invalid("capacity");
    var start = json.get("startsAt");
    if (start != null) {
      try {
        String value = start.asString();
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:00(?:\\.0+)?(?:Z|[+-][0-9]{2}:[0-9]{2})")) invalid("startsAt");
        OffsetDateTime.parse(value);
      } catch (java.time.DateTimeException exception) { invalid("startsAt"); }
    }
    return new HttpInputMessage() {
      public InputStream getBody() { return new ByteArrayInputStream(bytes); }
      public HttpHeaders getHeaders() { return message.getHeaders(); }
    };
  }
  private void invalid(String field) {
    throw new RecruitmentFailure(RecruitmentFailure.Code.VALIDATION_ERROR, List.of(field));
  }
}
