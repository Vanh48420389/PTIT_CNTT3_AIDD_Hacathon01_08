package com.tutorhub.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.tutorhub.dto.CompleteSessionRequest;
import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.dto.ExtendSessionRequest;
import com.tutorhub.dto.ReportSummaryResponse;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.SessionExtensionRepository;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {
  public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
  public static final int MAX_BOOKED_HOURS = 3;
  public static final int MAX_EXTENSION_COUNT = 2;
  public static final int EVENING_SURCHARGE_START_HOUR = 18;

  private final TutoringSessionRepository sessionRepository;
  private final TutorRepository tutorRepository;
  private final StudentRepository studentRepository;
  private final SessionExtensionRepository extensionRepository;
  private final String configuredToday;

  public SessionService(
      TutoringSessionRepository sessionRepository,
      TutorRepository tutorRepository,
      StudentRepository studentRepository,
      SessionExtensionRepository extensionRepository,
      @Value("${tutorhub.today:2026-12-23}") String configuredToday) {
    this.sessionRepository = sessionRepository;
    this.tutorRepository = tutorRepository;
    this.studentRepository = studentRepository;
    this.extensionRepository = extensionRepository;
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

  public List<TutoringSession> listSessions(String statusFilter, String rawStudentId) {
    SessionStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = SessionStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    Long studentId = null;
    if (rawStudentId != null && !rawStudentId.isEmpty()) {
      if (!rawStudentId.matches("^[1-9]\\d*$")) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive integer");
      }
      try {
        studentId = Long.parseLong(rawStudentId);
      } catch (NumberFormatException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive integer");
      }
      if (!studentRepository.existsById(studentId)) {
        throw new ApiException(HttpStatus.NOT_FOUND, "Student not found");
      }
    }

    final SessionStatus targetStatus = status;
    final Long targetStudentId = studentId;
    return sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc().stream()
        .filter(s -> targetStatus == null || s.getStatus() == targetStatus)
        .filter(s -> targetStudentId == null || (s.getStudent() != null && targetStudentId.equals(s.getStudent().getId())))
        .sorted(Comparator.comparing(TutoringSession::getSessionDate).reversed()
            .thenComparing(TutoringSession::getStartTime)
            .thenComparing(TutoringSession::getId))
        .toList();
  }

  public TutoringSession confirmSession(Long sessionId) {
    if (sessionId == null || sessionId <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid session id");
    }
    TutoringSession session = sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    if (session.getStatus() != SessionStatus.PENDING) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING sessions can be confirmed");
    }
    if (session.getSessionDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot confirm a session in the past");
    }
    session.setStatus(SessionStatus.CONFIRMED);
    return sessionRepository.save(session);
  }

  @Transactional
  public Map<String, Object> extendSession(Long sessionId, ExtendSessionRequest request) {
    if (sessionId == null || sessionId <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid session id");
    }
    JsonNode rawExtraHours = request == null ? null : request.getExtraHours();
    if (rawExtraHours == null || !rawExtraHours.isIntegralNumber() || !rawExtraHours.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be integer 1 or 2");
    }
    int extraHours = rawExtraHours.intValue();
    if (extraHours != 1 && extraHours != 2) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be integer 1 or 2");
    }

    TutoringSession session = sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    if (session.getStatus() != SessionStatus.PENDING && session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only PENDING or CONFIRMED sessions can be extended");
    }
    if (session.getSessionDate().isBefore(getToday())) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot extend a session in the past");
    }
    if (session.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Session has reached the maximum of 2 extensions");
    }

    int currentEndHour = session.getStartTime().getHour() + session.getHours();
    if (currentEndHour + extraHours > CLOSING_TIME.getHour()) {
      throw new ApiException(HttpStatus.CONFLICT, "Extended session cannot end after 21:00");
    }

    Student student = session.getStudent();
    if (bookedHoursInWeek(student.getId(), session.getSessionDate(), -1L) + extraHours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    int hourlyRate = session.getTutor().getHourlyRate();
    int fee = 0;
    for (int i = 0; i < extraHours; i++) {
      int slotStartHour = currentEndHour + i;
      fee += slotStartHour < EVENING_SURCHARGE_START_HOUR ? hourlyRate : (hourlyRate * 3) / 2;
    }

    LocalTime oldEndTime = session.getEndTime();
    LocalTime newEndTime = oldEndTime.plusHours(extraHours);

    session.setHours(session.getHours() + extraHours);
    session.setExtensionCount(session.getExtensionCount() + 1);
    session.setExtensionFee(session.getExtensionFee() + fee);
    TutoringSession savedSession = sessionRepository.save(session);

    SessionExtension extension = new SessionExtension();
    extension.setSession(savedSession);
    extension.setOldEndTime(oldEndTime);
    extension.setNewEndTime(newEndTime);
    extension.setExtraHours(extraHours);
    extension.setFee(fee);
    extension.setCreatedDate(getToday());
    extensionRepository.save(extension);

    List<SessionExtension> history = extensionRepository.findBySessionIdOrderByIdAsc(savedSession.getId());
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("session", savedSession);
    response.put("fee", fee);
    response.put("history", history);
    return response;
  }

  public List<SessionExtension> listSessionExtensions(Long sessionId) {
    if (sessionId == null || sessionId <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid session id");
    }
    if (!sessionRepository.existsById(sessionId)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Session not found");
    }
    return extensionRepository.findBySessionIdOrderByIdAsc(sessionId);
  }

  @Transactional
  public Map<String, Object> completeSession(Long sessionId, CompleteSessionRequest request) {
    if (sessionId == null || sessionId <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid session id");
    }

    int pointsUsed = 0;
    JsonNode rawPoints = request == null ? null : request.getPointsUsed();
    if (rawPoints != null && !rawPoints.isNull()) {
      if (!rawPoints.isIntegralNumber() || !rawPoints.canConvertToInt() || rawPoints.intValue() < 0) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "pointsUsed must be a non-negative integer");
      }
      pointsUsed = rawPoints.intValue();
    }

    Integer actualHours = null;
    JsonNode rawActualHours = request == null ? null : request.getActualHours();
    if (rawActualHours != null && !rawActualHours.isNull()) {
      if (!rawActualHours.isIntegralNumber() || !rawActualHours.canConvertToInt() || rawActualHours.intValue() < 1) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "actualHours must be a positive integer");
      }
      actualHours = rawActualHours.intValue();
    }

    TutoringSession session = sessionRepository.findById(sessionId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    if (session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only CONFIRMED sessions can be completed");
    }
    LocalDate today = getToday();
    if (session.getSessionDate().isAfter(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot complete a session scheduled after today");
    }
    if (actualHours != null && actualHours > session.getHours()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "actualHours must be between 1 and session hours");
    }

    int totalAmount;
    if (actualHours != null && actualHours < session.getHours()) {
      totalAmount = actualHours * session.getTutor().getHourlyRate();
      session.setHours(actualHours);
      session.setPrice(totalAmount);
      session.setExtensionFee(0);
    } else {
      totalAmount = session.getPrice() + session.getExtensionFee();
    }

    int maxPoints = (int) ((totalAmount * 30L) / 100_000L);
    if (pointsUsed > maxPoints) {
      throw new ApiException(HttpStatus.CONFLICT, "pointsUsed exceeds 30% of the total session amount");
    }

    Student student = session.getStudent();
    if (pointsUsed > student.getPoints()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student does not have enough points");
    }

    int paidAmount = totalAmount - pointsUsed * 1000;
    int pointsEarned = paidAmount / 10_000;
    int newStudentPoints = student.getPoints() - pointsUsed + pointsEarned;

    student.setPoints(newStudentPoints);
    studentRepository.save(student);

    session.setStatus(SessionStatus.COMPLETED);
    session.setPointsUsed(pointsUsed);
    session.setPaidAmount(paidAmount);
    session.setPointsEarned(pointsEarned);
    session.setCompletedDate(today);
    TutoringSession savedSession = sessionRepository.save(session);

    Map<String, Object> response = new LinkedHashMap<>();
    response.put("session", savedSession);
    response.put("studentPoints", newStudentPoints);
    return response;
  }

  public ReportSummaryResponse getSessionReport(String rawFrom, String rawTo) {
    LocalDate from = parseStrictDate(rawFrom, "from");
    LocalDate to = parseStrictDate(rawTo, "to");
    if (from.isAfter(to)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "from must be on or before to");
    }

    List<TutoringSession> sessions = sessionRepository.findBySessionDateBetween(from, to);
    int completedCount = 0;
    int cancelledCount = 0;
    int revenue = 0;
    for (TutoringSession s : sessions) {
      if (s.getStatus() == SessionStatus.COMPLETED) {
        completedCount++;
        revenue += s.getPaidAmount();
      } else if (s.getStatus() == SessionStatus.CANCELLED) {
        cancelledCount++;
      }
    }

    int total = completedCount + cancelledCount;
    int cancellationRate = total == 0 ? 0 : (int) ((cancelledCount * 200L + total) / (2L * total));
    return new ReportSummaryResponse(
        from.toString(), to.toString(), completedCount, cancelledCount, cancellationRate, revenue);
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
