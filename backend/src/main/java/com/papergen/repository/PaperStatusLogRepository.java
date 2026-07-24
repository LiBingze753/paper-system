package com.papergen.repository;

import com.papergen.entity.PaperStatusLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaperStatusLogRepository extends JpaRepository<PaperStatusLog, Long> {
    List<PaperStatusLog> findByPaperIdOrderByCreatedAtDesc(Long paperId);
}
