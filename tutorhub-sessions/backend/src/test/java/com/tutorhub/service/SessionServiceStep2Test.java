package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tutorhub.dto.ExtendSessionRequest;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Subject;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.SessionExtensionRepository;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SessionServiceStep2Test {
  @Mock private TutoringSessionRepository sessionRepository;
  @Mock private TutorRepository tutorRepository;
  @Mock private StudentRepository studentRepository;
  @Mock private SessionExtensionRepository extensionRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();
  private SessionService sessionService;

  @BeforeEach
  void setUp() {
    sessionService = new SessionService(
        sessionRepository, tutorRepository, studentRepository, extensionRepository, "2026-12-23");
  }

  private TutoringSession buildSession(
      Long id,
      int hourlyRate,
      Long studentId,
      int weeklyLimit,
      LocalDate date,
      LocalTime startTime,
      int hours,
      int price,
      SessionStatus status,
      int extensionCount,
      int extensionFee) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setName("Tutor");
    tutor.setSubject(Subject.MATH);
    tutor.setHourlyRate(hourlyRate);

    Student student = new Student();
    student.setId(studentId);
    student.setName("Student " + studentId);
    student.setWeeklyHourLimit(weeklyLimit);
    student.setPoints(100);

    TutoringSession session = new TutoringSession();
    session.setId(id);
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(date);
    session.setStartTime(startTime);
    session.setHours(hours);
    session.setPrice(price);
    session.setStatus(status);
    session.setExtensionCount(extensionCount);
    session.setExtensionFee(extensionFee);
    return session;
  }

  private ExtendSessionRequest req(String json) throws Exception {
    return objectMapper.readValue(json, ExtendSessionRequest.class);
  }

  @Test
  void extendSession_before1800_charges100PercentAndSavesHistory() throws Exception {
    TutoringSession session = buildSession(
        3L, 250000, 3L, 6, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 1, 250000, SessionStatus.PENDING, 0, 0);

    when(sessionRepository.findById(3L)).thenReturn(Optional.of(session));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(
        3L, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), SessionStatus.CANCELLED))
        .thenReturn(List.of(session));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(extensionRepository.save(any())).thenAnswer(inv -> {
      SessionExtension ext = inv.getArgument(0);
      ext.setId(10L);
      return ext;
    });
    when(extensionRepository.findBySessionIdOrderByIdAsc(3L)).thenAnswer(inv -> {
      SessionExtension saved = new SessionExtension();
      saved.setId(10L);
      saved.setSession(session);
      saved.setOldEndTime(LocalTime.of(10, 0));
      saved.setNewEndTime(LocalTime.of(11, 0));
      saved.setExtraHours(1);
      saved.setFee(250000);
      saved.setCreatedDate(LocalDate.of(2026, 12, 23));
      return List.of(saved);
    });

    Map<String, Object> result = sessionService.extendSession(3L, req("{\"extraHours\":1}"));

    assertEquals(250000, result.get("fee"));
    TutoringSession updated = (TutoringSession) result.get("session");
    assertEquals(2, updated.getHours());
    assertEquals(LocalTime.of(11, 0), updated.getEndTime());
    assertEquals(1, updated.getExtensionCount());
    assertEquals(250000, updated.getPrice());
    assertEquals(250000, updated.getExtensionFee());

    ArgumentCaptor<SessionExtension> captor = ArgumentCaptor.forClass(SessionExtension.class);
    verify(extensionRepository).save(captor.capture());
    assertEquals(LocalTime.of(10, 0), captor.getValue().getOldEndTime());
    assertEquals(LocalTime.of(11, 0), captor.getValue().getNewEndTime());
    assertEquals(1, captor.getValue().getExtraHours());
    assertEquals(250000, captor.getValue().getFee());
    assertEquals(LocalDate.of(2026, 12, 23), captor.getValue().getCreatedDate());

    List<?> history = (List<?>) result.get("history");
    assertEquals(1, history.size());
  }

  @Test
  void extendSession_crossing1800_splitsFee100And150AndAllowsOver3Hours() throws Exception {
    TutoringSession session = buildSession(
        8L, 180000, 4L, 10, LocalDate.of(2026, 12, 27), LocalTime.of(15, 0), 2, 360000, SessionStatus.CONFIRMED, 0, 0);

    when(sessionRepository.findById(8L)).thenReturn(Optional.of(session));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(
        4L, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), SessionStatus.CANCELLED))
        .thenReturn(List.of(session));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(extensionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(extensionRepository.findBySessionIdOrderByIdAsc(8L)).thenReturn(List.of());

    Map<String, Object> result = sessionService.extendSession(8L, req("{\"extraHours\":2}"));

    // 17:00-18:00 (180,000) + 18:00-19:00 (270,000) = 450,000
    assertEquals(450000, result.get("fee"));
    TutoringSession updated = (TutoringSession) result.get("session");
    assertEquals(4, updated.getHours());
    assertEquals(LocalTime.of(19, 0), updated.getEndTime());
    assertEquals(360000, updated.getPrice());
    assertEquals(450000, updated.getExtensionFee());
  }

  @Test
  void extendSession_exact2100AndExactWeeklyLimit_succeedsWith150Percent() throws Exception {
    TutoringSession session = buildSession(
        6L, 220000, 2L, 8, LocalDate.of(2026, 12, 24), LocalTime.of(19, 0), 1, 220000, SessionStatus.CONFIRMED, 0, 0);
    TutoringSession other = buildSession(
        2L, 180000, 2L, 8, LocalDate.of(2026, 12, 23), LocalTime.of(18, 0), 6, 360000, SessionStatus.PENDING, 0, 0);

    when(sessionRepository.findById(6L)).thenReturn(Optional.of(session));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(
        2L, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), SessionStatus.CANCELLED))
        .thenReturn(List.of(session, other));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(extensionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(extensionRepository.findBySessionIdOrderByIdAsc(6L)).thenReturn(List.of());

    Map<String, Object> result = sessionService.extendSession(6L, req("{\"extraHours\":1}"));

    assertEquals(330000, result.get("fee"));
    TutoringSession updated = (TutoringSession) result.get("session");
    assertEquals(LocalTime.of(21, 0), updated.getEndTime());
  }

  @Test
  void extendSession_rejectsInvalidExtraHoursWith400() throws Exception {
    for (String payload : List.of("{}", "{\"extraHours\":null}", "{\"extraHours\":0}", "{\"extraHours\":3}",
        "{\"extraHours\":-1}", "{\"extraHours\":1.5}", "{\"extraHours\":\"1\"}", "{\"extraHours\":true}")) {
      ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(8L, req(payload)));
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus(), "Expected 400 for payload: " + payload);
    }
  }

  @Test
  void extendSession_returns404WhenSessionNotFound() throws Exception {
    when(sessionRepository.findById(999L)).thenReturn(Optional.empty());

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(999L, req("{\"extraHours\":1}")));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void extendSession_returns409WhenCompletedOrCancelled() throws Exception {
    for (SessionStatus status : List.of(SessionStatus.COMPLETED, SessionStatus.CANCELLED)) {
      TutoringSession session = buildSession(
          11L, 150000, 3L, 6, LocalDate.of(2026, 12, 23), LocalTime.of(10, 0), 2, 300000, status, 0, 0);
      when(sessionRepository.findById(11L)).thenReturn(Optional.of(session));

      ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(11L, req("{\"extraHours\":1}")));
      assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }
  }

  @Test
  void extendSession_returns409WhenSessionDateInPast() throws Exception {
    TutoringSession past = buildSession(
        10L, 250000, 2L, 8, LocalDate.of(2026, 12, 22), LocalTime.of(18, 0), 2, 500000, SessionStatus.CONFIRMED, 0, 0);
    when(sessionRepository.findById(10L)).thenReturn(Optional.of(past));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(10L, req("{\"extraHours\":1}")));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendSession_returns409WhenAlreadyExtendedTwice() throws Exception {
    TutoringSession maxed = buildSession(
        7L, 200000, 3L, 6, LocalDate.of(2026, 12, 28), LocalTime.of(10, 0), 3, 200000, SessionStatus.PENDING, 2, 400000);
    when(sessionRepository.findById(7L)).thenReturn(Optional.of(maxed));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(7L, req("{\"extraHours\":1}")));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendSession_returns409WhenEndingAfter2100() throws Exception {
    TutoringSession late = buildSession(
        20L, 200000, 4L, 10, LocalDate.of(2026, 12, 30), LocalTime.of(20, 0), 1, 200000, SessionStatus.PENDING, 0, 0);
    when(sessionRepository.findById(20L)).thenReturn(Optional.of(late));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(20L, req("{\"extraHours\":1}")));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendSession_returns409WhenExceedingWeeklyHourLimit() throws Exception {
    TutoringSession s1 = buildSession(
        1L, 200000, 1L, 6, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, SessionStatus.CONFIRMED, 0, 0);
    TutoringSession s5 = buildSession(
        5L, 150000, 1L, 6, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), 2, 300000, SessionStatus.CONFIRMED, 0, 0);
    TutoringSession s21 = buildSession(
        21L, 250000, 1L, 6, LocalDate.of(2026, 12, 24), LocalTime.of(10, 0), 2, 500000, SessionStatus.PENDING, 0, 0);

    when(sessionRepository.findById(1L)).thenReturn(Optional.of(s1));
    when(sessionRepository.findByStudentIdAndSessionDateBetweenAndStatusNot(
        1L, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27), SessionStatus.CANCELLED))
        .thenReturn(List.of(s1, s5, s21));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.extendSession(1L, req("{\"extraHours\":1}")));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void listSessionExtensions_returns404WhenSessionNotFound() {
    when(sessionRepository.existsById(999L)).thenReturn(false);

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.listSessionExtensions(999L));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }
}
