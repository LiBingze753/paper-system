package com.papergen.repository;

import com.papergen.domain.EnableStatus;
import com.papergen.entity.College;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CollegeRepository extends JpaRepository<College, Long> {
    boolean existsByCode(String code);
    boolean existsByCodeAndIdNot(String code, Long id);
    Optional<College> findByCode(String code);
    List<College> findByStatus(EnableStatus status);
}
