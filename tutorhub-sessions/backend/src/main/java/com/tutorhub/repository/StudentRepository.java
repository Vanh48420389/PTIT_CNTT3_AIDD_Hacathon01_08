package com.tutorhub.repository;

import com.tutorhub.model.Student;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {
  List<Student> findAllByOrderByIdAsc();
}
