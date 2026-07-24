package com.papergen.repository;

import com.papergen.entity.PaperChapter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaperChapterRepository extends JpaRepository<PaperChapter, Long> {
    List<PaperChapter> findByPaperIdOrderBySortOrderAsc(Long paperId);

    List<PaperChapter> findByPaperIdOrderByLevelNoAscSortOrderAsc(Long paperId);

    long deleteByPaperId(Long paperId);
}
