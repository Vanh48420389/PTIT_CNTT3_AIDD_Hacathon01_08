package com.tutorhub.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tutorhub.exception.ApiException;
import com.tutorhub.exception.GlobalExceptionHandler;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SessionController.class)
@Import(GlobalExceptionHandler.class)
class SessionControllerStep1Test {
  @Autowired private MockMvc mockMvc;
  @MockBean private SessionService sessionService;

  @Test
  void listSessions_passesStatusAndStudentId() throws Exception {
    when(sessionService.listSessions("CONFIRMED", "1")).thenReturn(List.of());

    mockMvc.perform(get("/api/sessions").param("status", "CONFIRMED").param("studentId", "1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sessions").isArray());
  }

  @Test
  void confirmSession_returnsUpdatedSession() throws Exception {
    TutoringSession session = new TutoringSession();
    session.setId(2L);
    session.setSessionDate(LocalDate.of(2026, 12, 23));
    session.setStartTime(LocalTime.of(18, 0));
    session.setHours(2);
    session.setStatus(SessionStatus.CONFIRMED);

    when(sessionService.confirmSession(2L)).thenReturn(session);

    mockMvc.perform(post("/api/sessions/2/confirm"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.session.id").value(2))
        .andExpect(jsonPath("$.session.status").value("CONFIRMED"));
  }

  @Test
  void confirmSession_returns400JsonOnNonNumericId() throws Exception {
    mockMvc.perform(post("/api/sessions/abc/confirm"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").isNotEmpty());
  }

  @Test
  void confirmSession_propagates409ErrorJson() throws Exception {
    when(sessionService.confirmSession(19L))
        .thenThrow(new ApiException(HttpStatus.CONFLICT, "Cannot confirm a session in the past"));

    mockMvc.perform(post("/api/sessions/19/confirm"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Cannot confirm a session in the past"));
  }
}
