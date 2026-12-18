package com.tutorhub.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tutorhub.dto.ReportSummaryResponse;
import com.tutorhub.exception.GlobalExceptionHandler;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({SessionController.class, ReportController.class})
@Import(GlobalExceptionHandler.class)
class SessionAndReportControllerStep3Test {
  @Autowired private MockMvc mockMvc;
  @MockBean private SessionService sessionService;

  @Test
  void completeSession_returnsSessionAndStudentPoints() throws Exception {
    TutoringSession session = new TutoringSession();
    session.setId(1L);
    session.setSessionDate(LocalDate.of(2026, 12, 23));
    session.setStartTime(LocalTime.of(9, 0));
    session.setHours(1);
    session.setPrice(200000);
    session.setPointsUsed(50);
    session.setPaidAmount(150000);
    session.setPointsEarned(15);
    session.setStatus(SessionStatus.COMPLETED);
    session.setCompletedDate(LocalDate.of(2026, 12, 23));

    when(sessionService.completeSession(eq(1L), any()))
        .thenReturn(Map.of("session", session, "studentPoints", 85));

    mockMvc.perform(post("/api/sessions/1/complete")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"actualHours\":1,\"pointsUsed\":50}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.session.status").value("COMPLETED"))
        .andExpect(jsonPath("$.session.paidAmount").value(150000))
        .andExpect(jsonPath("$.studentPoints").value(85));
  }

  @Test
  void getSessionReport_returnsSummaryJson() throws Exception {
    ReportSummaryResponse report = new ReportSummaryResponse("2026-12-12", "2026-12-21", 6, 2, 25, 2470000);
    when(sessionService.getSessionReport("2026-12-12", "2026-12-21")).thenReturn(report);

    mockMvc.perform(get("/api/reports/sessions").param("from", "2026-12-12").param("to", "2026-12-21"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedCount").value(6))
        .andExpect(jsonPath("$.cancelledCount").value(2))
        .andExpect(jsonPath("$.cancellationRate").value(25))
        .andExpect(jsonPath("$.revenue").value(2470000));
  }

  @Test
  void getSessionReport_returns400WhenMissingParams() throws Exception {
    mockMvc.perform(get("/api/reports/sessions").param("from", "2026-12-12"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").isNotEmpty());
  }
}
