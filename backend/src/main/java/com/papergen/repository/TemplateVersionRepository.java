package com.papergen.repository;

import com.papergen.entity.TemplateVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TemplateVersionRepository extends JpaRepository<TemplateVersion, Long> {
    List<TemplateVersion> findByTemplateIdOrderByPublishedAtDesc(Long templateId);
    Optional<TemplateVersion> findByTemplateIdAndVersionNo(Long templateId, String versionNo);
}
