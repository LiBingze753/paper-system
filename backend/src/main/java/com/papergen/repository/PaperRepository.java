package com.papergen.repository;

import com.papergen.domain.PaperStatus;
import com.papergen.entity.Paper;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaperRepository extends JpaRepository<Paper, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Paper p where p.id = :id")
    Optional<Paper> findByIdForUpdate(@Param("id") Long id);

    List<Paper> findByStudentId(Long studentId);
    List<Paper> findByStatus(PaperStatus status);
    List<Paper> findByStudentIdOrderByUpdatedAtDesc(Long studentId);
    List<Paper> findByTeacherIdOrderByUpdatedAtDesc(Long teacherId);
    List<Paper> findAllByOrderByUpdatedAtDesc();
    List<Paper> findByTeacherIdAndStatusOrderBySubmittedAtAsc(Long teacherId, PaperStatus status);
    boolean existsByStudentId(Long studentId);
    boolean existsByTeacherId(Long teacherId);
}
