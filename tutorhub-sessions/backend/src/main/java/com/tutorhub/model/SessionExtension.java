package com.tutorhub.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "session_extensions")
public class SessionExtension {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_id", nullable = false)
  private TutoringSession session;

  @Column(name = "session_id", insertable = false, updatable = false)
  private Long sessionId;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "old_end_time", nullable = false)
  private LocalTime oldEndTime;

  @JsonFormat(pattern = "HH:mm")
  @Column(name = "new_end_time", nullable = false)
  private LocalTime newEndTime;

  @Column(name = "extra_hours", nullable = false)
  private int extraHours;

  @Column(nullable = false)
  private int fee;

  @Column(name = "created_date", nullable = false)
  private LocalDate createdDate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public TutoringSession getSession() { return session; }
  public void setSession(TutoringSession session) { this.session = session; }

  public Long getSessionId() {
    return sessionId != null ? sessionId : (session == null ? null : session.getId());
  }

  public LocalTime getOldEndTime() { return oldEndTime; }
  public void setOldEndTime(LocalTime oldEndTime) { this.oldEndTime = oldEndTime; }

  public LocalTime getNewEndTime() { return newEndTime; }
  public void setNewEndTime(LocalTime newEndTime) { this.newEndTime = newEndTime; }

  public int getExtraHours() { return extraHours; }
  public void setExtraHours(int extraHours) { this.extraHours = extraHours; }

  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }

  public LocalDate getCreatedDate() { return createdDate; }
  public void setCreatedDate(LocalDate createdDate) { this.createdDate = createdDate; }
}
