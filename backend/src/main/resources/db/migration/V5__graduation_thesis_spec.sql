ALTER TABLE paper_paper ADD COLUMN title_en VARCHAR(300) NULL;
ALTER TABLE paper_paper ADD COLUMN major_name VARCHAR(200) NULL;
ALTER TABLE paper_paper ADD COLUMN student_number VARCHAR(64) NULL;
ALTER TABLE paper_paper ADD COLUMN grade_name VARCHAR(64) NULL;
ALTER TABLE paper_paper ADD COLUMN work_type VARCHAR(16) NOT NULL DEFAULT 'THESIS';
ALTER TABLE paper_paper ADD COLUMN completion_year INTEGER NULL;
ALTER TABLE paper_paper ADD COLUMN completion_month INTEGER NULL;

ALTER TABLE paper_chapter ADD COLUMN section_key VARCHAR(64) NULL;

ALTER TABLE ref_reference ADD COLUMN reference_type VARCHAR(16) NOT NULL DEFAULT 'J';
ALTER TABLE ref_reference ADD COLUMN publisher VARCHAR(200) NULL;
ALTER TABLE ref_reference ADD COLUMN publication_place VARCHAR(200) NULL;
ALTER TABLE ref_reference ADD COLUMN url VARCHAR(1000) NULL;
ALTER TABLE ref_reference ADD COLUMN accessed_date VARCHAR(32) NULL;

-- Existing deployments need the formal template as a new immutable version as well.
INSERT INTO tm_template_version
    (template_id, version_no, structure_json, format_json, published_at, published_by)
SELECT t.id,
       'swufe-2026.1',
       '[{"key":"cover","title":"封面","required":true,"editable":false,"maxLevel":1},{"key":"originality","title":"本科毕业论文原创性及知识产权声明","required":true,"editable":false,"maxLevel":1},{"key":"abstract_zh","title":"摘要","required":true,"editable":true,"maxLevel":1},{"key":"keywords_zh","title":"关键词","required":true,"editable":true,"maxLevel":1},{"key":"abstract_en","title":"ABSTRACT","required":true,"editable":true,"maxLevel":1},{"key":"keywords_en","title":"KEY WORDS","required":true,"editable":true,"maxLevel":1},{"key":"toc","title":"目录","required":true,"editable":false,"maxLevel":1},{"key":"body","title":"正文","required":true,"editable":false,"maxLevel":3,"children":[{"key":"chapter_1","title":"1 绪论","required":true,"editable":true,"maxLevel":3},{"key":"chapter_2","title":"2 理论基础与文献综述","required":true,"editable":true,"maxLevel":3},{"key":"chapter_3","title":"3 研究设计","required":true,"editable":true,"maxLevel":3},{"key":"chapter_4","title":"4 分析与讨论","required":true,"editable":true,"maxLevel":3},{"key":"chapter_5","title":"5 结论","required":true,"editable":true,"maxLevel":3}]},{"key":"references","title":"参考文献","required":true,"editable":false,"maxLevel":1},{"key":"appendix","title":"附录","required":false,"editable":true,"maxLevel":2},{"key":"acknowledgements","title":"致谢","required":true,"editable":true,"maxLevel":1},{"key":"back_cover","title":"封底","required":true,"editable":false,"maxLevel":1}]',
       '{"page":{"size":"A4","margins":{"topMm":30,"bottomMm":30,"leftMm":30,"rightMm":30},"headerDistanceMm":15,"footerDistanceMm":15,"differentFirstPage":true},"body":{"fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":false,"alignment":"justify","lineSpacing":1.5,"firstLineIndentChars":2,"spaceBeforePt":0,"spaceAfterPt":0},"headings":{"h1":{"fontFamilyZh":"华文中宋","fontFamilyEn":"Times New Roman","fontSizePt":22,"bold":true,"alignment":"center","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":54,"spaceAfterPt":36},"h2":{"fontFamilyZh":"黑体","fontFamilyEn":"Times New Roman","fontSizePt":15,"bold":true,"alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":18,"spaceAfterPt":18},"h3":{"fontFamilyZh":"黑体","fontFamilyEn":"Times New Roman","fontSizePt":12,"bold":true,"alignment":"left","lineSpacing":1.5,"firstLineIndentChars":0,"spaceBeforePt":18,"spaceAfterPt":18}},"header":{"enabled":false,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":9,"alignment":"center"},"footer":{"enabled":true,"text":"","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":9,"alignment":"center","pageNumber":{"enabled":true,"format":"decimal","startAt":1,"alignment":"center"}},"references":{"style":"西财本科毕业论文规范","fontFamilyZh":"宋体","fontFamilyEn":"Times New Roman","fontSizePt":12,"lineSpacing":1.5,"hangingIndentChars":2}}',
       CURRENT_TIMESTAMP,
       NULL
FROM tm_template t
WHERE t.paper_type = 'graduation'
  AND NOT EXISTS (
      SELECT 1 FROM tm_template_version v
      WHERE v.template_id = t.id AND v.version_no = 'swufe-2026.1'
  );

UPDATE tm_template
SET current_version = 'swufe-2026.1',
    updated_at = CURRENT_TIMESTAMP
WHERE paper_type = 'graduation'
  AND EXISTS (
      SELECT 1 FROM tm_template_version v
      WHERE v.template_id = tm_template.id AND v.version_no = 'swufe-2026.1'
  );
