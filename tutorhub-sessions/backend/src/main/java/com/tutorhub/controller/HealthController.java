package com.tutorhub.controller;

import com.tutorhub.service.SessionService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {
  private final SessionService sessionService;

  public HealthController(SessionService sessionService) {
    this.sessionService = sessionService;
  }

  @GetMapping("/health")
  public Map<String, Object> health() {
    return Map.of("ok", true, "today", sessionService.getToday().toString());
  }
}
