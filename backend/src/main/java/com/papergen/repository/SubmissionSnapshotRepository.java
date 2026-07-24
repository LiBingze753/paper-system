package com.papergen.repository;

import com.papergen.entity.SubmissionSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubmissionSnapshotRepository extends JpaRepository<SubmissionSnapshot, Long> {
    List<SubmissionSnapshot> findByPaperIdOrderByVersionDesc(Long paperId);
    Optional<SubmissionSnapshot> findByPaperIdAndVersion(Long paperId, Integer version);
    Optional<SubmissionSnapshot> findByPaperIdAndCurrentTrue(Long paperId);
}
