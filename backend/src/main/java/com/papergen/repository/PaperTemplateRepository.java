package com.papergen.repository;

import com.papergen.domain.EnableStatus;
import com.papergen.entity.PaperTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaperTemplateRepository extends JpaRepository<PaperTemplate, Long> {
    boolean existsByCollegeId(Long collegeId);
    List<PaperTemplate> findByCollegeIdAndStatus(Long collegeId, EnableStatus status);
    List<PaperTemplate> findByStatus(EnableStatus status);
}
