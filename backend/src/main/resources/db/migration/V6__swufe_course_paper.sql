ALTER TABLE paper_paper ADD COLUMN course_name VARCHAR(200) NULL;
ALTER TABLE paper_paper ADD COLUMN academic_year VARCHAR(32) NULL;
ALTER TABLE paper_paper ADD COLUMN semester VARCHAR(16) NULL;

INSERT INTO tm_template_version
    (template_id, version_no, structure_json, format_json, published_at, published_by)
SELECT t.id,
       'swufe-course-2026.1',
       '[{"key":"cover","title":"封面","required":true,"editable":false,"maxLevel":1},{"key":"report_summary","title":"报告摘要","required":true,"editable":false,"maxLevel":1,"children":[{"key":"summary_methods","title":"主要模型方法","required":true,"editable":true,"maxLevel":1},{"key":"summary_best_performance","title":"模型的最佳性能","required":true,"editable":true,"maxLevel":1},{"key":"summary_word_count","title":"报告总字数","required":true,"editable":true,"maxLevel":1},{"key":"summary_code_lines","title":"代码行数","required":true,"editable":true,"maxLevel":1}]},{"key":"body","title":"报告正文","required":true,"editable":false,"maxLevel":1,"children":[{"key":"course_purpose","title":"一、课程设计目的介绍","required":true,"editable":true,"maxLevel":1},{"key":"model_principles","title":"二、选用的机器学习模型原理性介绍","required":true,"editable":true,"maxLevel":1},{"key":"analysis_process","title":"三、模型构建和数据分析过程","required":true,"editable":true,"maxLevel":1},{"key":"course_summary","title":"四、课程设计总结","required":true,"editable":true,"maxLevel":1}]},{"key":"references","title":"参考文献","required":false,"editable":false,"maxLevel":1}]',
       '{"page":{"size":"A4","margins":{"topMm":20,"bottomMm":4.3,"leftMm":31.7,"rightMm":31.7},"headerDistanceMm":15,"footerDistanceMm":15,"differentFirstPage":false},"body":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":false,"alignment":"justify","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":4,"spaceAfterPt":4},"headings":{"h1":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":16,"bold":true,"alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":6,"spaceAfterPt":6},"h2":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":14,"bold":true,"alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":10,"spaceAfterPt":4},"h3":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":true,"alignment":"left","lineSpacing":1,"firstLineIndentChars":0,"spaceBeforePt":0,"spaceAfterPt":0}},"header":{"enabled":false,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":9,"alignment":"center"},"footer":{"enabled":false,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":9,"alignment":"center","pageNumber":{"enabled":false,"format":"decimal","startAt":1,"alignment":"center"}},"references":{"style":"GB/T 7714-2015","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":10.5,"lineSpacing":1.5,"hangingIndentChars":2}}',
       CURRENT_TIMESTAMP,
       NULL
FROM tm_template t
WHERE t.paper_type = 'course'
  AND t.name = '西南财经大学课程论文模板'
  AND t.status = 'enabled'
  AND NOT EXISTS (
      SELECT 1 FROM tm_template_version v
      WHERE v.template_id = t.id AND v.version_no = 'swufe-course-2026.1'
  );

UPDATE tm_template
SET current_version = 'swufe-course-2026.1',
    updated_at = CURRENT_TIMESTAMP
WHERE paper_type = 'course'
  AND name = '西南财经大学课程论文模板'
  AND status = 'enabled'
  AND EXISTS (
      SELECT 1 FROM tm_template_version v
      WHERE v.template_id = tm_template.id AND v.version_no = 'swufe-course-2026.1'
  );
