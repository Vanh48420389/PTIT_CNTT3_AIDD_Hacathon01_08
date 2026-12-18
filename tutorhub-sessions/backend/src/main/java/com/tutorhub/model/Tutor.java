package com.tutorhub.model;

import jakarta.persistence.*;

@Entity
@Table(name = "tutors")
public class Tutor {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 100)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private Subject subject;

  @Column(name = "hourly_rate", nullable = false)
  private int hourlyRate;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  public Subject getSubject() { return subject; }
  public void setSubject(Subject subject) { this.subject = subject; }

  public int getHourlyRate() { return hourlyRate; }
  public void setHourlyRate(int hourlyRate) { this.hourlyRate = hourlyRate; }
}
