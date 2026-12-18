package com.tutorhub.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tutorhub.exception.GlobalExceptionHandler;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SessionController.class)
@Import(GlobalExceptionHandler.class)
class SessionControllerStep2Test {
  @Autowired private MockMvc mockMvc;
  @MockBean private SessionService sessionService;

  @Test
  void extendSession_returnsSessionFeeAndHistory() throws Exception {
    TutoringSession session = new TutoringSession();
    session.setId(8L);
    session.setSessionDate(LocalDate.of(2026, 12, 27));
    session.setStartTime(LocalTime.of(15, 0));
    session.setHours(4);
    session.setPrice(360000);
    session.setExtensionCount(1);
    session.setExtensionFee(450000);
    session.setStatus(SessionStatus.CONFIRMED);

    SessionExtension ext = new SessionExtension();
    ext.setId(1L);
    ext.setSession(session);
    ext.setOldEndTime(LocalTime.of(17, 0));
    ext.setNewEndTime(LocalTime.of(19, 0));
    ext.setExtraHours(2);
    ext.setFee(450000);
    ext.setCreatedDate(LocalDate.of(2026, 12, 23));

    when(sessionService.extendSession(eq(8L), any()))
        .thenReturn(Map.of("session", session, "fee", 450000, "history", List.of(ext)));

    mockMvc.perform(post("/api/sessions/8/extend")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraHours\":2}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.session.id").value(8))
        .andExpect(jsonPath("$.fee").value(450000))
        .andExpect(jsonPath("$.history[0].oldEndTime").value("17:00"))
        .andExpect(jsonPath("$.history[0].newEndTime").value("19:00"))
        .andExpect(jsonPath("$.history[0].fee").value(450000));
  }

  @Test
  void listSessionExtensions_returnsHistoryList() throws Exception {
    TutoringSession session = new TutoringSession();
    session.setId(8L);

    SessionExtension ext = new SessionExtension();
    ext.setId(1L);
    ext.setSession(session);
    ext.setOldEndTime(LocalTime.of(17, 0));
    ext.setNewEndTime(LocalTime.of(19, 0));
    ext.setExtraHours(2);
    ext.setFee(450000);
    ext.setCreatedDate(LocalDate.of(2026, 12, 23));

    when(sessionService.listSessionExtensions(8L)).thenReturn(List.of(ext));

    mockMvc.perform(get("/api/sessions/8/extensions"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.history[0].sessionId").value(8))
        .andExpect(jsonPath("$.history[0].extraHours").value(2));
  }
}
