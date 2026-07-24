package com.papergen.repository;

import com.papergen.entity.Reference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReferenceRepository extends JpaRepository<Reference, Long> {
    List<Reference> findByPaperIdOrderByOrderNoAsc(Long paperId);

    Optional<Reference> findTopByPaperIdOrderByOrderNoDesc(Long paperId);
}
