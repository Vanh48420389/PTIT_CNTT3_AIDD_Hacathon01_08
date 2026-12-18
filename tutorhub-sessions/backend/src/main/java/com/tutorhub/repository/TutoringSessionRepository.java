package com.tutorhub.repository;

import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.TutoringSession;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TutoringSessionRepository extends JpaRepository<TutoringSession, Long> {
  List<TutoringSession> findAllByOrderBySessionDateDescStartTimeAscIdAsc();

  List<TutoringSession> findByTutorIdAndSessionDateAndStatusNot(Long tutorId, LocalDate sessionDate, SessionStatus status);

  List<TutoringSession> findByStudentIdAndSessionDateAndStatusNot(Long studentId, LocalDate sessionDate, SessionStatus status);

  List<TutoringSession> findByStudentIdAndSessionDateBetweenAndStatusNot(
      Long studentId, LocalDate from, LocalDate to, SessionStatus status);

  List<TutoringSession> findBySessionDateBetween(LocalDate from, LocalDate to);
}
