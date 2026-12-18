package com.tutorhub.controller;

import com.tutorhub.model.Student;
import com.tutorhub.service.SessionService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/students")
public class StudentController {
  private final SessionService sessionService;

  public StudentController(SessionService sessionService) {
    this.sessionService = sessionService;
  }

  @GetMapping
  public Map<String, List<Student>> listStudents() {
    return Map.of("students", sessionService.listStudents());
  }
}
