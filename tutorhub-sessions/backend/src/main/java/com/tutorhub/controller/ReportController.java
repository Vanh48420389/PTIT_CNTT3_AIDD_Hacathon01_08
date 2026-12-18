package com.tutorhub.controller;

import com.tutorhub.dto.ReportSummaryResponse;
import com.tutorhub.service.SessionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
  private final SessionService sessionService;

  public ReportController(SessionService sessionService) {
    this.sessionService = sessionService;
  }

  @GetMapping({"/sessions", "/summary"})
  public ReportSummaryResponse getSessionReport(
      @RequestParam String from,
      @RequestParam String to) {
    return sessionService.getSessionReport(from, to);
  }
}
