-- Reset the whole database (also removes tables you created yourself), then reload sample data.
-- Stop the backend before running this file, start it again afterwards.
DROP DATABASE IF EXISTS tutorhub_db;
CREATE DATABASE tutorhub_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE tutorhub_db;

CREATE TABLE tutors (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  subject VARCHAR(10) NOT NULL,
  hourly_rate INT NOT NULL
);

CREATE TABLE students (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  weekly_hour_limit INT NOT NULL,
  points INT NOT NULL DEFAULT 0
);

CREATE TABLE sessions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tutor_id BIGINT NOT NULL,
  student_id BIGINT NOT NULL,
  session_date DATE NOT NULL,
  start_time TIME NOT NULL,
  hours INT NOT NULL,
  price INT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  extension_count INT NOT NULL DEFAULT 0,
  extension_fee INT NOT NULL DEFAULT 0,
  points_used INT NOT NULL DEFAULT 0,
  paid_amount INT NOT NULL DEFAULT 0,
  points_earned INT NOT NULL DEFAULT 0,
  completed_date DATE NULL,
  CONSTRAINT fk_sessions_tutor FOREIGN KEY (tutor_id) REFERENCES tutors(id),
  CONSTRAINT fk_sessions_student FOREIGN KEY (student_id) REFERENCES students(id)
);

-- Default system date (TUTORHUB_TODAY): 2026-12-23

INSERT INTO tutors (id, name, subject, hourly_rate) VALUES
  (1, 'Nguyen Thanh Tam', 'MATH', 200000),
  (2, 'Tran Bao Ngoc', 'MATH', 160000),
  (3, 'Le Hoang Phuc', 'ENGLISH', 180000),
  (4, 'Ta Minh Quan', 'ENGLISH', 150000),
  (5, 'Vu Duc Minh', 'CODING', 250000),
  (6, 'Do Khanh Linh', 'CODING', 220000);

INSERT INTO students (id, name, weekly_hour_limit, points) VALUES
  (1, 'Nguyen Gia Huy', 6, 120),
  (2, 'Tran Minh Chau', 8, 40),
  (3, 'Le Bao Anh', 6, 0),
  (4, 'Pham Quoc Khanh', 10, 300);

INSERT INTO sessions (id, tutor_id, student_id, session_date, start_time, hours, price, status, extension_count, extension_fee, points_used, paid_amount, points_earned, completed_date) VALUES
  ( 1, 1, 1, '2026-12-23', '09:00:00', 2, 400000, 'CONFIRMED', 0, 0, 0, 0, 0, NULL),
  ( 2, 3, 2, '2026-12-23', '18:00:00', 2, 360000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  ( 3, 5, 3, '2026-12-23', '09:00:00', 1, 250000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  ( 4, 2, 4, '2026-12-24', '14:00:00', 2, 320000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  ( 5, 4, 1, '2026-12-26', '17:00:00', 2, 300000, 'CONFIRMED', 0, 0, 0, 0, 0, NULL),
  ( 6, 6, 2, '2026-12-24', '19:00:00', 1, 220000, 'CONFIRMED', 0, 0, 0, 0, 0, NULL),
  ( 7, 1, 3, '2026-12-28', '10:00:00', 3, 200000, 'PENDING', 2, 400000, 0, 0, 0, NULL),
  ( 8, 3, 4, '2026-12-27', '15:00:00', 2, 360000, 'CONFIRMED', 0, 0, 0, 0, 0, NULL),
  ( 9, 2, 1, '2026-12-25', '08:00:00', 2, 320000, 'CANCELLED', 0, 0, 0, 0, 0, NULL),
  (10, 5, 2, '2026-12-22', '18:00:00', 2, 500000, 'CONFIRMED', 0, 0, 0, 0, 0, NULL),
  (11, 4, 3, '2026-12-21', '16:00:00', 2, 300000, 'COMPLETED', 0, 0, 0, 300000, 30, '2026-12-21'),
  (12, 6, 4, '2026-12-19', '09:00:00', 3, 660000, 'COMPLETED', 0, 0, 50, 610000, 61, '2026-12-19'),
  (13, 1, 2, '2026-12-18', '19:00:00', 2, 200000, 'COMPLETED', 1, 300000, 0, 500000, 50, '2026-12-18'),
  (14, 3, 1, '2026-12-17', '17:00:00', 2, 360000, 'CANCELLED', 0, 0, 0, 0, 0, NULL),
  (15, 2, 3, '2026-12-16', '14:00:00', 2, 320000, 'COMPLETED', 0, 0, 0, 320000, 32, '2026-12-16'),
  (16, 5, 4, '2026-12-15', '10:00:00', 2, 500000, 'CANCELLED', 0, 0, 0, 0, 0, NULL),
  (17, 6, 1, '2026-12-12', '15:00:00', 2, 440000, 'COMPLETED', 0, 0, 0, 440000, 44, '2026-12-12'),
  (18, 4, 2, '2026-12-29', '09:00:00', 2, 300000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  (19, 3, 3, '2026-12-20', '18:00:00', 1, 180000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  (20, 1, 4, '2026-12-30', '20:00:00', 1, 200000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  (21, 5, 1, '2026-12-24', '10:00:00', 2, 500000, 'PENDING', 0, 0, 0, 0, 0, NULL),
  (22, 2, 2, '2026-12-21', '19:00:00', 2, 320000, 'COMPLETED', 0, 0, 20, 300000, 30, '2026-12-21');
