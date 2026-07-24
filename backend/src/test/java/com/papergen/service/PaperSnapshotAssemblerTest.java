package com.papergen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.document.RichDocumentCodec;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.document.TemplateStructureCodec;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.entity.Paper;
import com.papergen.entity.College;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperResource;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.TemplateVersion;
import com.papergen.entity.SysUser;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.TemplateVersionRepository;
import com.papergen.repository.SysUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaperSnapshotAssemblerTest {
    @TempDir
    Path storage;

    @Test
    void assemblesCanonicalPaperChaptersResourcesAndReferences() throws Exception {
        PaperRepository papers = mock(PaperRepository.class);
        PaperChapterRepository chapters = mock(PaperChapterRepository.class);
        PaperResourceRepository resources = mock(PaperResourceRepository.class);
        TemplateVersionRepository versions = mock(TemplateVersionRepository.class);
        PaperTemplateRepository templates = mock(PaperTemplateRepository.class);
        SysUserRepository users = mock(SysUserRepository.class);
        CollegeRepository colleges = mock(CollegeRepository.class);
        JdbcTemplate jdbc = referenceJdbcTemplate();

        Paper paper = new Paper();
        paper.setId(1L);
        paper.setTitle("论文");
        paper.setStudentId(10L);
        paper.setTemplateVersionId(7L);
        paper.setStatus(PaperStatus.draft);
        paper.setLocked(false);
        paper.setLockVersion(0);
        PaperChapter chapter = new PaperChapter();
        chapter.setId(2L);
        chapter.setPaperId(1L);
        chapter.setTitle("正文");
        chapter.setLevelNo(1);
        chapter.setSortOrder(0);
        chapter.setLockVersion(3);
        PaperResource image = new PaperResource();
        image.setId(4L);
        image.setPaperId(1L);
        image.setChapterId(2L);
        image.setOriginalName("图.png");
        image.setMimeType("image/png");
        image.setSizeBytes(8L);
        image.setStorageKey("image.png");
        byte[] imageBytes = {1, 2, 3, 4};
        Files.write(storage.resolve("image.png"), imageBytes);
        TemplateVersion version = new TemplateVersion();
        version.setId(7L);
        version.setTemplateId(6L);
        version.setVersionNo("1.2.0");
        version.setStructureJson("[{\"key\":\"body\",\"title\":\"正文\"}]");
        version.setFormatJson("{}");
        PaperTemplate template = new PaperTemplate();
        template.setId(6L);
        template.setPaperType(PaperType.course);
        SysUser student = new SysUser();
        student.setId(10L);
        student.setName("student");
        student.setCollegeId(3L);
        College college = new College();
        college.setId(3L);
        college.setName("college");

        when(papers.findById(1L)).thenReturn(Optional.of(paper));
        when(chapters.findByPaperIdOrderBySortOrderAsc(1L)).thenReturn(List.of(chapter));
        when(resources.findByPaperIdOrderByChapterIdAscIdAsc(1L)).thenReturn(List.of(image));
        when(versions.findById(7L)).thenReturn(Optional.of(version));
        when(templates.findById(6L)).thenReturn(Optional.of(template));
        when(users.findById(10L)).thenReturn(Optional.of(student));
        when(colleges.findById(3L)).thenReturn(Optional.of(college));

        ObjectMapper mapper = new ObjectMapper();
        PaperSnapshotAssembler assembler = new PaperSnapshotAssembler(
                papers, chapters, resources, versions, templates, users, colleges, jdbc,
                new RichDocumentCodec(mapper), new TemplateStructureCodec(mapper),
                new TemplateFormatCodec(mapper), storage.toString());
        Map<String, Object> result = assembler.assemble(1L);

        @SuppressWarnings("unchecked")
        var paperMap = (Map<String, Object>) result.get("paper");
        assertThat(paperMap).containsEntry("paperType", PaperType.course)
                .containsEntry("studentName", "student")
                .containsEntry("collegeName", "college")
                .containsKeys("courseName", "academicYear", "semester");
        @SuppressWarnings("unchecked")
        var templateMap = (Map<String, Object>) result.get("template");
        assertThat(templateMap).containsEntry("version", "1.2.0").containsKeys("structure", "format");
        @SuppressWarnings("unchecked")
        var chapterMap = (Map<String, Object>) ((List<?>) result.get("chapters")).get(0);
        assertThat(chapterMap).containsKeys("contentJson", "editable");
        assertThat((List<?>) chapterMap.get("resources")).hasSize(1);
        @SuppressWarnings("unchecked")
        var liveResource = (Map<String, Object>) ((List<?>) chapterMap.get("resources")).get(0);
        assertThat(liveResource).doesNotContainKey("contentBase64");

        @SuppressWarnings("unchecked")
        Map<String, Object> snapshotResult = assembler.assembleForSnapshot(1L);
        @SuppressWarnings("unchecked")
        var snapshotPaper = (Map<String, Object>) snapshotResult.get("paper");
        assertThat(snapshotPaper).containsEntry("studentName", "student").containsEntry("collegeName", "college");
        @SuppressWarnings("unchecked")
        var snapshotChapter = (Map<String, Object>) ((List<?>) snapshotResult.get("chapters")).get(0);
        @SuppressWarnings("unchecked")
        var snapshotResource = (Map<String, Object>) ((List<?>) snapshotChapter.get("resources")).get(0);
        assertThat(snapshotResource).containsEntry("contentBase64", Base64.getEncoder().encodeToString(imageBytes));
        @SuppressWarnings("unchecked")
        var reference = (Map<String, Object>) ((List<?>) result.get("references")).get(0);
        assertThat(reference).containsEntry("issueNo", "2").containsEntry("referenceType", "J");
    }

    private static JdbcTemplate referenceJdbcTemplate() {
        var dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:snapshot_assembler;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE ref_reference (id BIGINT, paper_id BIGINT, authors VARCHAR(500), "
                + "title VARCHAR(300), reference_type VARCHAR(16), source VARCHAR(200), publication_year INT, volume VARCHAR(50), "
                + "issue_no VARCHAR(50), pages VARCHAR(50), doi VARCHAR(200), publisher VARCHAR(200), "
                + "publication_place VARCHAR(200), url VARCHAR(1000), accessed_date VARCHAR(32), order_no INT)");
        jdbc.update("INSERT INTO ref_reference VALUES "
                + "(9, 1, '作者', '文献', 'J', '期刊', 2026, '1', '2', '3-4', null, null, null, null, null, 1)");
        return jdbc;
    }
}
