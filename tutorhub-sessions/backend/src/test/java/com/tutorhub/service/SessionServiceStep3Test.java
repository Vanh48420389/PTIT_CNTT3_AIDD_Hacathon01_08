package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tutorhub.dto.CompleteSessionRequest;
import com.tutorhub.dto.ExtendSessionRequest;
import com.tutorhub.dto.ReportSummaryResponse;
import com.tutorhub.exception.ApiException;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SessionServiceStep3Test {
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
      int studentPoints,
      LocalDate date,
      LocalTime startTime,
      int hours,
      int price,
      int extensionFee,
      SessionStatus status) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setName("Tutor");
    tutor.setSubject(Subject.MATH);
    tutor.setHourlyRate(hourlyRate);

    Student student = new Student();
    student.setId(studentId);
    student.setName("Student " + studentId);
    student.setWeeklyHourLimit(8);
    student.setPoints(studentPoints);

    TutoringSession session = new TutoringSession();
    session.setId(id);
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(date);
    session.setStartTime(startTime);
    session.setHours(hours);
    session.setPrice(price);
    session.setExtensionFee(extensionFee);
    session.setStatus(status);
    return session;
  }

  private CompleteSessionRequest completeReq(String json) throws Exception {
    return objectMapper.readValue(json, CompleteSessionRequest.class);
  }

  @Test
  void completeSession_withoutPoints_updatesSessionAndStudentPoints() throws Exception {
    TutoringSession session = buildSession(
        10L, 250000, 2L, 40, LocalDate.of(2026, 12, 22), LocalTime.of(18, 0), 2, 500000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(10L)).thenReturn(Optional.of(session));
    when(studentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result = sessionService.completeSession(10L, null);

    TutoringSession updated = (TutoringSession) result.get("session");
    assertEquals(SessionStatus.COMPLETED, updated.getStatus());
    assertEquals(0, updated.getPointsUsed());
    assertEquals(500000, updated.getPaidAmount());
    assertEquals(50, updated.getPointsEarned());
    assertEquals(LocalDate.of(2026, 12, 23), updated.getCompletedDate());
    assertEquals(90, result.get("studentPoints"));
    assertEquals(90, updated.getStudent().getPoints());
  }

  @Test
  void completeSession_withMax30PercentPoints_succeedsIncludingExtensionFee() throws Exception {
    // price=200000, extensionFee=300000 -> total=500000 -> maxPoints=150
    TutoringSession session = buildSession(
        1L, 200000, 1L, 200, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 200000, 300000, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));
    when(studentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result = sessionService.completeSession(1L, completeReq("{\"pointsUsed\":150}"));

    TutoringSession updated = (TutoringSession) result.get("session");
    assertEquals(150, updated.getPointsUsed());
    assertEquals(350000, updated.getPaidAmount());
    assertEquals(35, updated.getPointsEarned());
    assertEquals(85, result.get("studentPoints")); // 200 - 150 + 35
  }

  @Test
  void completeSession_shortenedByTutor_recalculatesPriceCapAndEarnedPoints() throws Exception {
    // Session #1: 2h, rate 200k, student points=120; actualHours=1 -> total=200k, maxPoints=60, pointsUsed=50 -> paid=150k, earned=15, newPoints=85
    TutoringSession session = buildSession(
        1L, 200000, 1L, 120, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));
    when(studentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result = sessionService.completeSession(1L, completeReq("{\"actualHours\":1,\"pointsUsed\":50}"));

    TutoringSession updated = (TutoringSession) result.get("session");
    assertEquals(SessionStatus.COMPLETED, updated.getStatus());
    assertEquals(1, updated.getHours());
    assertEquals(LocalTime.of(10, 0), updated.getEndTime());
    assertEquals(200000, updated.getPrice());
    assertEquals(0, updated.getExtensionFee());
    assertEquals(50, updated.getPointsUsed());
    assertEquals(150000, updated.getPaidAmount());
    assertEquals(15, updated.getPointsEarned());
    assertEquals(85, result.get("studentPoints"));
  }

  @Test
  void completeSession_shortenedByTutor_rejectsPointsOverNew30PercentCapWith409() throws Exception {
    TutoringSession session = buildSession(
        1L, 200000, 1L, 120, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));

    ApiException ex = assertThrows(
        ApiException.class,
        () -> sessionService.completeSession(1L, completeReq("{\"actualHours\":1,\"pointsUsed\":70}")));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void completeSession_rejectsPointsOverStudentBalanceWith409() throws Exception {
    TutoringSession session = buildSession(
        10L, 250000, 2L, 40, LocalDate.of(2026, 12, 22), LocalTime.of(18, 0), 2, 500000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(10L)).thenReturn(Optional.of(session));

    ApiException ex = assertThrows(
        ApiException.class,
        () -> sessionService.completeSession(10L, completeReq("{\"pointsUsed\":50}")));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void completeSession_rejectsFutureSessionAndNonConfirmedStatusWith409() throws Exception {
    TutoringSession future = buildSession(
        5L, 150000, 1L, 120, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), 2, 300000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(5L)).thenReturn(Optional.of(future));
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.completeSession(5L, null)).getStatus());

    for (SessionStatus status : List.of(SessionStatus.PENDING, SessionStatus.COMPLETED, SessionStatus.CANCELLED)) {
      TutoringSession nonConfirmed = buildSession(
          2L, 180000, 2L, 40, LocalDate.of(2026, 12, 23), LocalTime.of(18, 0), 2, 360000, 0, status);
      when(sessionRepository.findById(2L)).thenReturn(Optional.of(nonConfirmed));
      assertEquals(HttpStatus.CONFLICT,
          assertThrows(ApiException.class, () -> sessionService.completeSession(2L, null)).getStatus());
    }
  }

  @Test
  void completeSession_rejectsInvalidPointsAndActualHoursWith400() throws Exception {
    for (String bad : List.of("{\"pointsUsed\":-1}", "{\"pointsUsed\":1.5}", "{\"pointsUsed\":\"10\"}",
        "{\"actualHours\":0}", "{\"actualHours\":1.5}", "{\"actualHours\":\"1\"}")) {
      ApiException ex = assertThrows(ApiException.class, () -> sessionService.completeSession(1L, completeReq(bad)));
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus(), "Expected 400 for: " + bad);
    }

    TutoringSession session = buildSession(
        1L, 200000, 1L, 120, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));
    ApiException ex = assertThrows(
        ApiException.class,
        () -> sessionService.completeSession(1L, completeReq("{\"actualHours\":3}")));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void completeSession_afterCompletion_confirmAndExtendReturn409() throws Exception {
    TutoringSession session = buildSession(
        1L, 200000, 1L, 120, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), 2, 400000, 0, SessionStatus.CONFIRMED);
    when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));
    when(studentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    sessionService.completeSession(1L, null);

    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.confirmSession(1L)).getStatus());
    ExtendSessionRequest extReq = objectMapper.readValue("{\"extraHours\":1}", ExtendSessionRequest.class);
    assertEquals(HttpStatus.CONFLICT,
        assertThrows(ApiException.class, () -> sessionService.extendSession(1L, extReq)).getStatus());
  }

  @Test
  void getSessionReport_countsOnlyCompletedAndCancelledWithHalfUpRounding() {
    // 5 completed + 2 cancelled => 2/7 = 28.57% => 29; 1 PENDING & 1 CONFIRMED ignored
    TutoringSession c1 = buildSession(11L, 150000, 3L, 0, LocalDate.of(2026, 12, 21), LocalTime.of(16, 0), 2, 300000, 0, SessionStatus.COMPLETED);
    c1.setPaidAmount(300000);
    TutoringSession c2 = buildSession(12L, 220000, 4L, 0, LocalDate.of(2026, 12, 19), LocalTime.of(9, 0), 3, 660000, 0, SessionStatus.COMPLETED);
    c2.setPaidAmount(610000);
    TutoringSession c3 = buildSession(13L, 200000, 2L, 0, LocalDate.of(2026, 12, 18), LocalTime.of(19, 0), 2, 200000, 300000, SessionStatus.COMPLETED);
    c3.setPaidAmount(500000);
    TutoringSession c4 = buildSession(15L, 160000, 3L, 0, LocalDate.of(2026, 12, 16), LocalTime.of(14, 0), 2, 320000, 0, SessionStatus.COMPLETED);
    c4.setPaidAmount(320000);
    TutoringSession c5 = buildSession(22L, 160000, 2L, 0, LocalDate.of(2026, 12, 21), LocalTime.of(19, 0), 2, 320000, 0, SessionStatus.COMPLETED);
    c5.setPaidAmount(300000);
    TutoringSession x1 = buildSession(14L, 180000, 1L, 0, LocalDate.of(2026, 12, 17), LocalTime.of(17, 0), 2, 360000, 0, SessionStatus.CANCELLED);
    TutoringSession x2 = buildSession(16L, 250000, 4L, 0, LocalDate.of(2026, 12, 15), LocalTime.of(10, 0), 2, 500000, 0, SessionStatus.CANCELLED);
    TutoringSession p1 = buildSession(19L, 180000, 3L, 0, LocalDate.of(2026, 12, 20), LocalTime.of(18, 0), 1, 180000, 0, SessionStatus.PENDING);

    when(sessionRepository.findBySessionDateBetween(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 21)))
        .thenReturn(List.of(c1, c2, c3, c4, c5, x1, x2, p1));

    ReportSummaryResponse report = sessionService.getSessionReport("2026-12-15", "2026-12-21");

    assertEquals(5, report.getCompletedCount());
    assertEquals(2, report.getCancelledCount());
    assertEquals(29, report.getCancellationRate());
    assertEquals(2030000, report.getRevenue());
  }

  @Test
  void getSessionReport_handlesExactHalfAndZeroDenominator() {
    // 1 cancelled / 8 total = 12.5% -> rounds UP to 13%
    TutoringSession x1 = buildSession(1L, 100000, 1L, 0, LocalDate.of(2026, 12, 15), LocalTime.of(9, 0), 1, 100000, 0, SessionStatus.CANCELLED);
    List<TutoringSession> eight = new java.util.ArrayList<>();
    eight.add(x1);
    for (long i = 2; i <= 8; i++) {
      TutoringSession c = buildSession(i, 100000, 1L, 0, LocalDate.of(2026, 12, 15), LocalTime.of(9, 0), 1, 100000, 0, SessionStatus.COMPLETED);
      c.setPaidAmount(100000);
      eight.add(c);
    }
    when(sessionRepository.findBySessionDateBetween(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15)))
        .thenReturn(eight);

    ReportSummaryResponse halfUp = sessionService.getSessionReport("2026-12-15", "2026-12-15");
    assertEquals(13, halfUp.getCancellationRate());

    when(sessionRepository.findBySessionDateBetween(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2)))
        .thenReturn(List.of());
    ReportSummaryResponse empty = sessionService.getSessionReport("2026-12-01", "2026-12-02");
    assertEquals(0, empty.getCompletedCount());
    assertEquals(0, empty.getCancelledCount());
    assertEquals(0, empty.getCancellationRate());
    assertEquals(0, empty.getRevenue());
  }

  @Test
  void getSessionReport_rejectsInvalidDatesOrFromAfterToWith400() {
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.getSessionReport(null, "2026-12-21")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.getSessionReport("2026-12-21", null)).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.getSessionReport("2026-02-30", "2026-12-21")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> sessionService.getSessionReport("2026-12-25", "2026-12-20")).getStatus());
  }
}
