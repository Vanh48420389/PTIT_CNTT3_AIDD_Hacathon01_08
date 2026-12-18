package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SessionServiceStep1Test {
  @Mock private TutoringSessionRepository sessionRepository;
  @Mock private TutorRepository tutorRepository;
  @Mock private StudentRepository studentRepository;
  @Mock private SessionExtensionRepository extensionRepository;

  private SessionService sessionService;

  @BeforeEach
  void setUp() {
    sessionService = new SessionService(
        sessionRepository, tutorRepository, studentRepository, extensionRepository, "2026-12-23");
  }

  private TutoringSession buildSession(Long id, Long studentId, LocalDate date, LocalTime startTime, SessionStatus status) {
    Tutor tutor = new Tutor();
    tutor.setId(1L);
    tutor.setName("Nguyen Thanh Tam");
    tutor.setSubject(Subject.MATH);
    tutor.setHourlyRate(200000);

    Student student = new Student();
    student.setId(studentId);
    student.setName("Student " + studentId);
    student.setWeeklyHourLimit(6);
    student.setPoints(100);

    TutoringSession session = new TutoringSession();
    session.setId(id);
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(date);
    session.setStartTime(startTime);
    session.setHours(2);
    session.setPrice(400000);
    session.setStatus(status);
    return session;
  }

  @Test
  void listSessions_sortsByDateDescStartTimeAscIdAsc() {
    TutoringSession s2 = buildSession(2L, 2L, LocalDate.of(2026, 12, 23), LocalTime.of(18, 0), SessionStatus.PENDING);
    TutoringSession s3 = buildSession(3L, 3L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), SessionStatus.PENDING);
    TutoringSession s1 = buildSession(1L, 1L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), SessionStatus.CONFIRMED);
    TutoringSession s4 = buildSession(4L, 4L, LocalDate.of(2026, 12, 24), LocalTime.of(14, 0), SessionStatus.PENDING);

    when(sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc())
        .thenReturn(List.of(s2, s3, s1, s4));

    List<TutoringSession> result = sessionService.listSessions(null, null);

    assertEquals(List.of(4L, 1L, 3L, 2L), result.stream().map(TutoringSession::getId).toList());
  }

  @Test
  void listSessions_filtersByStudentIdAndStatusKeepingOrder() {
    TutoringSession s1 = buildSession(1L, 1L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), SessionStatus.CONFIRMED);
    TutoringSession s5 = buildSession(5L, 1L, LocalDate.of(2026, 12, 26), LocalTime.of(17, 0), SessionStatus.CONFIRMED);
    TutoringSession s21 = buildSession(21L, 1L, LocalDate.of(2026, 12, 24), LocalTime.of(10, 0), SessionStatus.PENDING);
    TutoringSession s6 = buildSession(6L, 2L, LocalDate.of(2026, 12, 24), LocalTime.of(19, 0), SessionStatus.CONFIRMED);

    when(studentRepository.existsById(1L)).thenReturn(true);
    when(sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc())
        .thenReturn(List.of(s1, s5, s21, s6));

    List<TutoringSession> result = sessionService.listSessions("CONFIRMED", "1");

    assertEquals(List.of(5L, 1L), result.stream().map(TutoringSession::getId).toList());
  }

  @Test
  void listSessions_rejectsNonPositiveOrNonNumericStudentIdWith400() {
    for (String bad : List.of("abc", "0", "-3", "1.5")) {
      ApiException ex = assertThrows(ApiException.class, () -> sessionService.listSessions(null, bad));
      assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
  }

  @Test
  void listSessions_rejectsNonExistentStudentIdWith404() {
    when(studentRepository.existsById(999L)).thenReturn(false);

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.listSessions(null, "999"));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void listSessions_rejectsInvalidStatusWith400() {
    ApiException ex = assertThrows(ApiException.class, () -> sessionService.listSessions("UNKNOWN", null));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void confirmSession_confirmsPendingSessionOnToday() {
    TutoringSession session = buildSession(2L, 2L, LocalDate.of(2026, 12, 23), LocalTime.of(18, 0), SessionStatus.PENDING);
    when(sessionRepository.findById(2L)).thenReturn(Optional.of(session));
    when(sessionRepository.save(any(TutoringSession.class))).thenAnswer(inv -> inv.getArgument(0));

    TutoringSession confirmed = sessionService.confirmSession(2L);

    assertEquals(SessionStatus.CONFIRMED, confirmed.getStatus());
    verify(sessionRepository).save(session);
  }

  @Test
  void confirmSession_returns404WhenSessionNotFound() {
    when(sessionRepository.findById(999L)).thenReturn(Optional.empty());

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.confirmSession(999L));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void confirmSession_returns409WhenSessionIsNotPending() {
    for (SessionStatus status : List.of(SessionStatus.CONFIRMED, SessionStatus.COMPLETED, SessionStatus.CANCELLED)) {
      TutoringSession session = buildSession(1L, 1L, LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), status);
      when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));

      ApiException ex = assertThrows(ApiException.class, () -> sessionService.confirmSession(1L));
      assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }
  }

  @Test
  void confirmSession_returns409WhenSessionDateIsBeforeToday() {
    TutoringSession pastSession = buildSession(19L, 3L, LocalDate.of(2026, 12, 20), LocalTime.of(18, 0), SessionStatus.PENDING);
    when(sessionRepository.findById(19L)).thenReturn(Optional.of(pastSession));

    ApiException ex = assertThrows(ApiException.class, () -> sessionService.confirmSession(19L));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }
}
