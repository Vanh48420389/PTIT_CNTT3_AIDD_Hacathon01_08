package com.tutorhub.service;

import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SessionService {
  public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
  public static final int MAX_BOOKED_HOURS = 3;

  private final TutoringSessionRepository sessionRepository;
  private final TutorRepository tutorRepository;
  private final StudentRepository studentRepository;
  private final String configuredToday;

  public SessionService(
      TutoringSessionRepository sessionRepository,
      TutorRepository tutorRepository,
      StudentRepository studentRepository,
      @Value("${tutorhub.today:2026-12-23}") String configuredToday) {
    this.sessionRepository = sessionRepository;
    this.tutorRepository = tutorRepository;
    this.studentRepository = studentRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  public List<Tutor> listTutors() {
    return tutorRepository.findAllByOrderByIdAsc();
  }

  public List<Student> listStudents() {
    return studentRepository.findAllByOrderByIdAsc();
  }

  public List<TutoringSession> listSessions(String statusFilter) {
    SessionStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = SessionStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    List<TutoringSession> sessions = sessionRepository.findAllByOrderBySessionDateDescStartTimeDescIdDesc();
    if (status != null) {
      final SessionStatus targetStatus = status;
      sessions = sessions.stream().filter(s -> s.getStatus() == targetStatus).toList();
    }
    return sessions;
  }

  /** Hours of the student's sessions (not CANCELLED) in the Monday-Sunday week of the given date. */
  private int bookedHoursInWeek(Long studentId, LocalDate date, Long ignoredSessionId) {
    LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    LocalDate weekEnd = weekStart.plusDays(6);
    return sessionRepository
        .findByStudentIdAndSessionDateBetweenAndStatusNot(studentId, weekStart, weekEnd, SessionStatus.CANCELLED)
        .stream()
        .filter(s -> !s.getId().equals(ignoredSessionId))
        .mapToInt(TutoringSession::getHours)
        .sum();
  }

  public TutoringSession createSession(CreateSessionRequest request) {
    if (request == null || request.getTutorId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "tutorId is required");
    }
    if (request.getStudentId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "studentId is required");
    }
    Tutor tutor = tutorRepository.findById(request.getTutorId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Tutor not found"));
    Student student = studentRepository.findById(request.getStudentId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found"));
    LocalDate sessionDate = parseStrictDate(request.getSessionDate(), "sessionDate");
    if (sessionDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "sessionDate cannot be in the past");
    }
    String rawStart = request.getStartTime();
    if (rawStart == null || !rawStart.matches("^\\d{2}:00$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime must be a whole hour HH:00");
    }
    LocalTime startTime;
    try {
      startTime = LocalTime.parse(rawStart);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime is not a valid time");
    }
    Integer hours = request.getHours();
    if (hours == null || hours < 1 || hours > MAX_BOOKED_HOURS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "hours must be 1, 2 or 3");
    }
    if (startTime.isBefore(OPENING_TIME) || startTime.getHour() + hours > CLOSING_TIME.getHour()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A session must be between 08:00 and 21:00");
    }
    if (!sessionRepository.findByTutorIdAndSessionDateAndStatusNot(
        tutor.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Tutor already has a session on this date");
    }
    if (!sessionRepository.findByStudentIdAndSessionDateAndStatusNot(
        student.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student already has a session on this date");
    }
    if (bookedHoursInWeek(student.getId(), sessionDate, -1L) + hours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(sessionDate);
    session.setStartTime(startTime);
    session.setHours(hours);
    session.setPrice(hours * tutor.getHourlyRate());
    session.setStatus(SessionStatus.PENDING);
    return sessionRepository.save(session);
  }
}
