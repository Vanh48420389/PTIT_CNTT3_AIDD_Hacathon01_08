package com.tutorhub.controller;

import com.tutorhub.model.Tutor;
import com.tutorhub.service.SessionService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tutors")
public class TutorController {
  private final SessionService sessionService;

  public TutorController(SessionService sessionService) {
    this.sessionService = sessionService;
  }

  @GetMapping
  public Map<String, List<Tutor>> listTutors() {
    return Map.of("tutors", sessionService.listTutors());
  }
}
