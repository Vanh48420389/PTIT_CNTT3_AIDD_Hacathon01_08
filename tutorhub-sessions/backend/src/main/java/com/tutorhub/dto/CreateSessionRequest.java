package com.tutorhub.dto;

public class CreateSessionRequest {
  private Long tutorId;
  private Long studentId;
  private String sessionDate;
  private String startTime;
  private Integer hours;

  public Long getTutorId() { return tutorId; }
  public void setTutorId(Long tutorId) { this.tutorId = tutorId; }

  public Long getStudentId() { return studentId; }
  public void setStudentId(Long studentId) { this.studentId = studentId; }

  public String getSessionDate() { return sessionDate; }
  public void setSessionDate(String sessionDate) { this.sessionDate = sessionDate; }

  public String getStartTime() { return startTime; }
  public void setStartTime(String startTime) { this.startTime = startTime; }

  public Integer getHours() { return hours; }
  public void setHours(Integer hours) { this.hours = hours; }
}
