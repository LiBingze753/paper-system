package com.papergen.repository;

import com.papergen.entity.ReviewRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewRecordRepository extends JpaRepository<ReviewRecord, Long> {
    List<ReviewRecord> findByPaperIdOrderByCreatedAtDesc(Long paperId);
}
