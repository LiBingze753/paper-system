package com.papergen.repository;

import com.papergen.entity.Citation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CitationRepository extends JpaRepository<Citation, Long> {
    List<Citation> findByChapterIdOrderByIdAsc(Long chapterId);

    long deleteByChapterId(Long chapterId);

    boolean existsByReferenceId(Long referenceId);
}
