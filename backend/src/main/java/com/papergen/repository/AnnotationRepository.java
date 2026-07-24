package com.papergen.repository;

import com.papergen.entity.Annotation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnnotationRepository extends JpaRepository<Annotation, Long> {
    List<Annotation> findByPaperIdAndDeletedFalse(Long paperId);
}
