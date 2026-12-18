package com.tutorhub.repository;

import com.tutorhub.model.Tutor;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TutorRepository extends JpaRepository<Tutor, Long> {
  List<Tutor> findAllByOrderByIdAsc();
}
