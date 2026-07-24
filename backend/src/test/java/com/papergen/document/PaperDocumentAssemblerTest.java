package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.entity.College;
import com.papergen.entity.Paper;
import com.papergen.entity.PaperChapter;
import com.papergen.entity.PaperResource;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.Reference;
import com.papergen.entity.SysUser;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperChapterRepository;
import com.papergen.repository.PaperRepository;
import com.papergen.repository.PaperResourceRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.ReferenceRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaperDocumentAssemblerTest {
    private PaperRepository papers;
    private PaperChapterRepository chapters;
    private PaperResourceRepository resources;
    private ReferenceRepository references;
    private TemplateVersionRepository versions;
    private PaperTemplateRepository templates;
    private SysUserRepository users;
    private CollegeRepository colleges;
    private PaperDocumentAssembler assembler;

    @BeforeEach
    void setUp() {
        papers = mock(PaperRepository.class);
        chapters = mock(PaperChapterRepository.class);
        resources = mock(PaperResourceRepository.class);
        references = mock(ReferenceRepository.class);
        versions = mock(TemplateVersionRepository.class);
        templates = mock(PaperTemplateRepository.class);
        users = mock(SysUserRepository.class);
        colleges = mock(CollegeRepository.class);
        ObjectMapper mapper = new ObjectMapper();
        assembler = new PaperDocumentAssembler(papers, chapters, resources, references, versions,
                templates, users, colleges, new RichDocumentCodec(mapper),
                new TemplateStructureCodec(mapper), new TemplateFormatCodec(mapper), mapper);
    }

    @Test
    void assemblesFrozenTemplateRichContentResourcesAndReferenceNumbers() {
        Paper paper = new Paper();
        paper.setId(1L);
        paper.setTitle("结构化论文");
        paper.setStudentId(10L);
        paper.setTemplateVersionId(7L);
        paper.setStatus(PaperStatus.draft);
        paper.setCourseName("Java");
        paper.setAcademicYear("2025-2026");
        paper.setSemester("Spring");
        PaperChapter chapter = new PaperChapter();
        chapter.setId(2L);
        chapter.setPaperId(1L);
        chapter.setTitle("正文");
        chapter.setLevelNo(1);
        chapter.setSortOrder(0);
        chapter.setContent("legacy content");
        chapter.setRequiredFlag(true);
        chapter.setEditableFlag(true);
        PaperResource image = new PaperResource();
        image.setId(4L);
        image.setPaperId(1L);
        image.setChapterId(2L);
        image.setMimeType("image/png");
        image.setOriginalName("figure.png");
        image.setStorageKey("safe.png");
        Reference first = reference(9L, 2, "Second in database order field");
        Reference second = reference(8L, 1, "First reference");
        TemplateVersion version = new TemplateVersion();
        version.setId(7L);
        version.setTemplateId(6L);
        version.setVersionNo("1.2.0");
        version.setStructureJson("[{\"key\":\"body\",\"title\":\"正文\"}]");
        version.setFormatJson("{\"margin\":{\"left\":\"3cm\"}}");
        PaperTemplate template = new PaperTemplate();
        template.setId(6L);
        template.setPaperType(PaperType.graduation);
        SysUser student = new SysUser();
        student.setId(10L);
        student.setName("张同学");
        student.setCollegeId(3L);
        College college = new College();
        college.setId(3L);
        college.setName("计算机学院");

        when(papers.findById(1L)).thenReturn(Optional.of(paper));
        when(chapters.findByPaperIdOrderBySortOrderAsc(1L)).thenReturn(List.of(chapter));
        when(resources.findByPaperIdOrderByChapterIdAscIdAsc(1L)).thenReturn(List.of(image));
        when(references.findByPaperIdOrderByOrderNoAsc(1L)).thenReturn(List.of(second, first));
        when(versions.findById(7L)).thenReturn(Optional.of(version));
        when(templates.findById(6L)).thenReturn(Optional.of(template));
        when(users.findById(10L)).thenReturn(Optional.of(student));
        when(colleges.findById(3L)).thenReturn(Optional.of(college));

        PaperDocumentModel result = assembler.assemble(1L);
        assertThat(result.paper().courseName()).isEqualTo("Java");
        assertThat(result.paper().academicYear()).isEqualTo("2025-2026");
        assertThat(result.paper().semester()).isEqualTo("Spring");

        assertThat(result.paper().title()).isEqualTo("结构化论文");
        assertThat(result.paper().studentName()).isEqualTo("张同学");
        assertThat(result.paper().collegeName()).isEqualTo("计算机学院");
        assertThat(result.template().version()).isEqualTo("1.2.0");
        assertThat(result.format().page().margins().leftMm()).isEqualTo(30.0);
        assertThat(result.chapters().get(0).content().path("type").asText()).isEqualTo("doc");
        assertThat(result.chapters().get(0).content().toString()).contains("legacy content");
        assertThat(result.resources()).extracting(PaperDocumentModel.ResourceItem::id).containsExactly(4L);
        assertThat(result.referenceNumbers()).containsEntry(8L, 1).containsEntry(9L, 2);
    }

    private Reference reference(Long id, int order, String title) {
        Reference reference = new Reference();
        reference.setId(id);
        reference.setPaperId(1L);
        reference.setAuthors("Author");
        reference.setTitle(title);
        reference.setOrderNo(order);
        return reference;
    }
}
