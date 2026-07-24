package com.papergen.repository;

import com.papergen.entity.PaperResource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaperResourceRepository extends JpaRepository<PaperResource, Long> {
    List<PaperResource> findByChapterIdOrderByIdAsc(Long chapterId);
    List<PaperResource> findByPaperIdOrderByChapterIdAscIdAsc(Long paperId);
}
