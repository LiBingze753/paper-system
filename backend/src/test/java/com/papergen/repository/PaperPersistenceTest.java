package com.papergen.repository;

import com.papergen.domain.OperatorRole;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.SnapshotType;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.SubmissionSnapshot;
import com.papergen.entity.SysUser;
import com.papergen.entity.TemplateVersion;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:paper_persistence;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.demo-data.enabled=true",
        "app.jwt.secret=test-only-jwt-secret-key-with-at-least-32-bytes"
})
@Transactional
class PaperPersistenceTest {
    @Autowired
    PaperRepository paperRepository;

    @Autowired
    PaperChapterRepository chapterRepository;

    @Autowired
    SubmissionSnapshotRepository snapshotRepository;

    @Autowired
    SysUserRepository userRepository;

    @Autowired
    TemplateVersionRepository templateVersionRepository;

    @Autowired
    EntityManager entityManager;

    @Test
    void storesSharedPaperAndChapterContract() {
        SysUser student = userRepository.findByUsername("student").orElseThrow();
        TemplateVersion templateVersion = templateVersionRepository.findAll().get(0);

        Paper paper = new Paper();
        paper.setTitle("并行开发契约论文");
        paper.setStudentId(student.getId());
        paper.setTemplateVersionId(templateVersion.getId());
        paper.setStatus(PaperStatus.draft);
        paper = paperRepository.saveAndFlush(paper);

        SubmissionSnapshot snapshot = new SubmissionSnapshot();
        snapshot.setPaperId(paper.getId());
        snapshot.setVersion(1);
        snapshot.setContentJson("{\"title\":\"baseline\"}");
        snapshot.setSnapshotType(SnapshotType.student_submit);
        snapshot.setOperatorId(student.getId());
        snapshot.setOperatorRole(OperatorRole.student);
        snapshot.setCurrent(true);
        snapshot = snapshotRepository.saveAndFlush(snapshot);

        assertThat(snapshot.getVersion()).isEqualTo(1);
        assertThat(snapshot.getCurrent()).isTrue();

        PaperChapter body = chapter(paper.getId(), 2, "正文", false);
        PaperChapter abstractChapter = chapter(paper.getId(), 1, "摘要", true);
        chapterRepository.saveAllAndFlush(List.of(body, abstractChapter));

        Long paperId = paper.getId();
        entityManager.clear();

        Paper reloaded = paperRepository.findById(paperId).orElseThrow();
        List<PaperChapter> chapters = chapterRepository.findByPaperIdOrderBySortOrderAsc(paperId);

        assertThat(reloaded.getStudentId()).isEqualTo(student.getId());
        assertThat(reloaded.getTemplateVersionId()).isEqualTo(templateVersion.getId());
        assertThat(reloaded.getStatus()).isEqualTo(PaperStatus.draft);
        assertThat(reloaded.getLockVersion()).isZero();
        assertThat(chapters).extracting(PaperChapter::getTitle)
                .containsExactly("摘要", "正文");
        assertThat(chapters.get(0).isRequiredFlag()).isTrue();
    }

    private static PaperChapter chapter(Long paperId, int sortOrder, String title, boolean required) {
        PaperChapter chapter = new PaperChapter();
        chapter.setPaperId(paperId);
        chapter.setLevelNo(1);
        chapter.setSortOrder(sortOrder);
        chapter.setTitle(title);
        chapter.setContent("<p>测试内容</p>");
        chapter.setRequiredFlag(required);
        return chapter;
    }
}
