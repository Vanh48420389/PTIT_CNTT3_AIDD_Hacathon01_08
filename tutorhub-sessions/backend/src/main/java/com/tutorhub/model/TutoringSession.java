package com.tutorhub.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "sessions")
public class TutoringSession {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.EAGER, optional = false)
  @JoinColumn(name = "tutor_id", nullable = false)
  private Tutor tutor;

  @ManyToOne(fetch = FetchType.EAGER, optional = false)
  @JoinColumn(name = "student_id", nullable = false)
  private Student student;

  @Column(name = "session_date", nullable = false)
  private LocalDate sessionDate;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "start_time", nullable = false)
  private LocalTime startTime;

  @Column(nullable = false)
  private int hours;

  @Column(nullable = false)
  private int price;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private SessionStatus status = SessionStatus.PENDING;

  @Column(name = "extension_count", nullable = false)
  private int extensionCount = 0;

  @Column(name = "extension_fee", nullable = false)
  private int extensionFee = 0;

  @Column(name = "points_used", nullable = false)
  private int pointsUsed = 0;

  @Column(name = "paid_amount", nullable = false)
  private int paidAmount = 0;

  @Column(name = "points_earned", nullable = false)
  private int pointsEarned = 0;

  @Column(name = "completed_date")
  private LocalDate completedDate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Tutor getTutor() { return tutor; }
  public void setTutor(Tutor tutor) { this.tutor = tutor; }

  public Student getStudent() { return student; }
  public void setStudent(Student student) { this.student = student; }

  public LocalDate getSessionDate() { return sessionDate; }
  public void setSessionDate(LocalDate sessionDate) { this.sessionDate = sessionDate; }

  public LocalTime getStartTime() { return startTime; }
  public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

  /** End time = start time + hours (not stored). */
  @JsonFormat(pattern = "HH:mm")
  public LocalTime getEndTime() { return startTime == null ? null : startTime.plusHours(hours); }

  public int getHours() { return hours; }
  public void setHours(int hours) { this.hours = hours; }

  public int getPrice() { return price; }
  public void setPrice(int price) { this.price = price; }

  public SessionStatus getStatus() { return status; }
  public void setStatus(SessionStatus status) { this.status = status; }

  public int getExtensionCount() { return extensionCount; }
  public void setExtensionCount(int extensionCount) { this.extensionCount = extensionCount; }

  public int getExtensionFee() { return extensionFee; }
  public void setExtensionFee(int extensionFee) { this.extensionFee = extensionFee; }

  public int getPointsUsed() { return pointsUsed; }
  public void setPointsUsed(int pointsUsed) { this.pointsUsed = pointsUsed; }

  public int getPaidAmount() { return paidAmount; }
  public void setPaidAmount(int paidAmount) { this.paidAmount = paidAmount; }

  public int getPointsEarned() { return pointsEarned; }
  public void setPointsEarned(int pointsEarned) { this.pointsEarned = pointsEarned; }

  public LocalDate getCompletedDate() { return completedDate; }
  public void setCompletedDate(LocalDate completedDate) { this.completedDate = completedDate; }
}
