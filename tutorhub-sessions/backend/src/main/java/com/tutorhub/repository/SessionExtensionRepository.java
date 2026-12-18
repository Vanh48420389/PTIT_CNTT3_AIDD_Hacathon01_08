package com.tutorhub.repository;

import com.tutorhub.model.SessionExtension;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionExtensionRepository extends JpaRepository<SessionExtension, Long> {
  @Query("SELECT e FROM SessionExtension e WHERE e.session.id = :sessionId ORDER BY e.id ASC")
  List<SessionExtension> findBySessionIdOrderByIdAsc(@Param("sessionId") Long sessionId);
}
