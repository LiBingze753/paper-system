package com.papergen.config;

import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import com.papergen.domain.UserRole;
import com.papergen.entity.College;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.SysUser;
import com.papergen.entity.TemplateVersion;
import com.papergen.repository.CollegeRepository;
import com.papergen.repository.PaperTemplateRepository;
import com.papergen.repository.SysUserRepository;
import com.papergen.repository.TemplateVersionRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * 演示数据：与概要/管理端演示账号一致。
 * 课程论文模板对齐西南财经大学《课程论文封面模板》结构与排版要求。
 */
@Component
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {
    private final SysUserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final PaperTemplateRepository templateRepository;
    private final TemplateVersionRepository versionRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(SysUserRepository userRepository,
                           CollegeRepository collegeRepository,
                           PaperTemplateRepository templateRepository,
                           TemplateVersionRepository versionRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.templateRepository = templateRepository;
        this.versionRepository = versionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        College cs = college("计算机与人工智能学院", "CS", EnableStatus.enabled);
        college("软件学院", "SE", EnableStatus.enabled);
        college("人工智能学院", "AI", EnableStatus.disabled);

        user("admin", "admin123", "系统管理员", UserRole.admin, null);
        user("student", "stu123", "演示学生", UserRole.student, cs.getId());
        user("teacher", "tea123", "演示教师", UserRole.teacher, cs.getId());

        String graduationStructure = """
                [{"key":"cover","title":"封面","required":true,"editable":false,"maxLevel":1},
                {"key":"originality","title":"本科毕业论文原创性及知识产权声明","required":true,"editable":false,"maxLevel":1},
                {"key":"abstract_zh","title":"摘要","required":true,"editable":true,"maxLevel":1},
                {"key":"keywords_zh","title":"关键词","required":true,"editable":true,"maxLevel":1},
                {"key":"abstract_en","title":"ABSTRACT","required":true,"editable":true,"maxLevel":1},
                {"key":"keywords_en","title":"KEY WORDS","required":true,"editable":true,"maxLevel":1},
                {"key":"toc","title":"目录","required":true,"editable":false,"maxLevel":1},
                {"key":"body","title":"正文","required":true,"editable":false,"maxLevel":3,
                 "children":[
                   {"key":"chapter_1","title":"1 绪论","required":true,"editable":true,"maxLevel":3},
                   {"key":"chapter_2","title":"2 理论基础与文献综述","required":true,"editable":true,"maxLevel":3},
                   {"key":"chapter_3","title":"3 研究设计","required":true,"editable":true,"maxLevel":3},
                   {"key":"chapter_4","title":"4 分析与讨论","required":true,"editable":true,"maxLevel":3},
                   {"key":"chapter_5","title":"5 结论","required":true,"editable":true,"maxLevel":3}
                 ]},
                {"key":"references","title":"参考文献","required":true,"editable":false,"maxLevel":1},
                {"key":"appendix","title":"附录","required":false,"editable":true,"maxLevel":2},
                {"key":"acknowledgements","title":"致谢","required":true,"editable":true,"maxLevel":1},
                {"key":"back_cover","title":"封底","required":true,"editable":false,"maxLevel":1}]
                """;
        String graduationFormat = """
                {"page":{"size":"A4","margins":{"topMm":30,"bottomMm":30,"leftMm":30,"rightMm":30},
                 "headerDistanceMm":15,"footerDistanceMm":15,"differentFirstPage":true},
                 "body":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":false,
                  "alignment":"justify","lineSpacing":1.5,"firstLineIndentChars":2,"spaceBeforePt":0,"spaceAfterPt":0},
                 "headings":{"h1":{"fontFamilyZh":"华文中宋","fontFamilyEn":"Times New Roman","fontSizePt":22,"bold":true,
                  "alignment":"center","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":54,"spaceAfterPt":36},
                  "h2":{"fontFamilyZh":"黑体","fontFamilyEn":"Times New Roman","fontSizePt":15,"bold":true,
                  "alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":18,"spaceAfterPt":18},
                  "h3":{"fontFamilyZh":"黑体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":true,
                  "alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":18,"spaceAfterPt":18}},
                 "header":{"enabled":false,"text":"","fontFamilyZh":"宋体",
                  "fontFamilyEn":"Times New Roman","fontSizePt":9,"alignment":"center"},
                 "footer":{"enabled":true,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman",
                  "fontSizePt":9,"alignment":"center","pageNumber":{"enabled":true,"format":"decimal","startAt":1,"alignment":"center"}},
                 "references":{"style":"西财本科毕业论文规范","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman",
                  "fontSizePt":12,"lineSpacing":1.5,"hangingIndentChars":2}}
                """;

        template("计算机与人工智能学院毕业论文模板", PaperType.graduation, cs.getId(), graduationStructure, graduationFormat);
        template("西南财经大学课程论文模板", PaperType.course, cs.getId(),
                formalCourseStructure(), formalCourseFormat());
        template("计算机与人工智能学院项目论文模板", PaperType.project, cs.getId(), graduationStructure, graduationFormat);
    }

    private College college(String name, String code, EnableStatus status) {
        College c = new College();
        c.setName(name);
        c.setCode(code);
        c.setStatus(status);
        return collegeRepository.save(c);
    }

    private void user(String username, String password, String name, UserRole role, Long collegeId) {
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setName(name);
        u.setRole(role);
        u.setCollegeId(collegeId);
        u.setStatus(EnableStatus.enabled);
        userRepository.save(u);
    }

    private void template(String name,
                          PaperType paperType,
                          Long collegeId,
                          String structure,
                          String format) {
        PaperTemplate template = new PaperTemplate();
        template.setName(name);
        template.setCollegeId(collegeId);
        template.setPaperType(paperType);
        template.setStatus(EnableStatus.enabled);
        template.setCurrentVersion("1.0.0");
        if (paperType == PaperType.graduation) {
            template.setCurrentVersion("swufe-2026.1");
        } else if (paperType == PaperType.course) {
            template.setCurrentVersion("swufe-course-2026.1");
        }
        template = templateRepository.save(template);

        TemplateVersion version = new TemplateVersion();
        version.setTemplateId(template.getId());
        version.setVersionNo(template.getCurrentVersion());
        version.setStructureJson(structure);
        version.setFormatJson(format);
        version.setPublishedAt(Instant.now());
        versionRepository.save(version);
    }

    private static String formalCourseStructure() {
        return """
                [{"key":"cover","title":"封面","required":true,"editable":false,"maxLevel":1},
                {"key":"report_summary","title":"报告摘要","required":true,"editable":false,"maxLevel":1,
                 "children":[
                   {"key":"summary_methods","title":"主要模型方法","required":true,"editable":true,"maxLevel":1},
                   {"key":"summary_best_performance","title":"模型的最佳性能","required":true,"editable":true,"maxLevel":1},
                   {"key":"summary_word_count","title":"报告总字数","required":true,"editable":true,"maxLevel":1},
                   {"key":"summary_code_lines","title":"代码行数","required":true,"editable":true,"maxLevel":1}
                 ]},
                {"key":"body","title":"报告正文","required":true,"editable":false,"maxLevel":1,
                 "children":[
                   {"key":"report_body","title":"报告正文（标题与内容由学生自行确定）","required":true,"editable":true,"maxLevel":3}
                 ]},
                {"key":"references","title":"参考文献","required":false,"editable":false,"maxLevel":1}]
                """;
    }

    private static String formalCourseFormat() {
        return """
                {"page":{"size":"A4","margins":{"topMm":20,"bottomMm":4.3,"leftMm":31.7,"rightMm":31.7},
                 "headerDistanceMm":15,"footerDistanceMm":15,"differentFirstPage":false},
                 "body":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":false,
                  "alignment":"justify","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":4,"spaceAfterPt":4},
                 "headings":{"h1":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":16,"bold":true,
                  "alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":6,"spaceAfterPt":6},
                  "h2":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":14,"bold":true,
                  "alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":10,"spaceAfterPt":4},
                  "h3":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":true,
                  "alignment":"left","lineSpacing":1,"firstLineIndentChars":0,"spaceBeforePt":0,"spaceAfterPt":0}},
                 "header":{"enabled":false,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":9,"alignment":"center"},
                 "footer":{"enabled":false,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman",
                  "fontSizePt":9,"alignment":"center","pageNumber":{"enabled":false,"format":"decimal","startAt":1,"alignment":"center"}},
                 "references":{"style":"GB/T 7714-2015","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman",
                  "fontSizePt":10.5,"lineSpacing":1.5,"hangingIndentChars":2}}
                """;
    }
}
