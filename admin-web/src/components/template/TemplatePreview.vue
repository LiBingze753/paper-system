<script setup>
import { computed } from 'vue'
import { createDefaultFormat, normalizeTemplateModel } from './templateModel'
import { buildTemplatePageStyle, isFormalCoursePreview } from './templatePreviewModel'

const props = defineProps({
  structure: { type: Array, default: () => [] },
  format: { type: Object, default: () => createDefaultFormat() },
  paperType: { type: String, default: 'graduation' },
  templateVersion: { type: String, default: '' },
  title: { type: String, default: '论文题目示例' },
})

const model = computed(() => normalizeTemplateModel(
  { structure: props.structure, format: props.format },
  props.paperType,
))
const formalCourse = computed(() => isFormalCoursePreview(
  props.paperType,
  model.value.structure,
  props.templateVersion,
))
const pageStyle = computed(() => buildTemplatePageStyle(model.value.format))
const courseCoverStyle = computed(() => ({
  ...pageStyle.value,
  padding: '20mm 13mm 8mm',
}))
const headingStyle = (level) => {
  const style = model.value.format.headings[`h${level}`]
  return {
    fontFamily: `${style.fontFamilyZh}, ${style.fontFamilyEn}, sans-serif`,
    fontSize: `${style.fontSizePt}pt`,
    fontWeight: style.bold ? 700 : 400,
    textAlign: style.alignment,
    lineHeight: style.lineSpacing,
    margin: `${style.spaceBeforePt}pt 0 ${style.spaceAfterPt}pt`,
  }
}
</script>

<template>
  <div class="preview-shell">
    <div v-if="formalCourse" class="page-stack formal-course-preview">
      <article class="a4-preview course-cover-page" :style="courseCoverStyle">
        <img
          class="course-watermark"
          src="/templates/swufe-course-logo.jpeg"
          alt="西南财经大学校徽水印"
        />
        <div class="course-cover-content">
          <div class="course-school-cn">西南财经大学</div>
          <div class="course-school-en">Southwestern University of Finance and Economics</div>
          <div class="course-report-name">课程设计报告</div>

          <dl class="course-cover-fields">
            <dt>题　　目：</dt><dd>课程论文题目示例</dd>
            <dt>课程名称：</dt><dd>《课程名称示例》</dd>
            <dt>学生学号：</dt><dd>2026000000</dd>
            <dt>学生姓名：</dt><dd>张同学</dd>
            <dt>学　　院：</dt><dd>示例学院</dd>
            <dt>年级专业：</dt><dd>2026 级　示例专业</dd>
            <dt>学年学期：</dt><dd>2025—2026 学年　第 2 学期</dd>
          </dl>

          <section class="course-review-box">
            <span class="course-review-comment">评语：</span>
            <div class="course-review-result">得　分：</div>
            <div class="course-review-signature">评阅教师签字：</div>
            <div class="course-review-date">年　　月</div>
          </section>
        </div>
      </article>

      <article class="a4-preview course-content-page" :style="pageStyle">
        <h1 class="course-report-label">报告摘要</h1>
        <table class="course-summary-table">
          <tbody>
            <tr><th>主要模型方法：</th><td>示例模型方法与数据分析流程</td></tr>
            <tr><th>模型的最佳性能：</th><td>示例评价指标与实验结果</td></tr>
            <tr><th>报告总字数</th><td>约 5000 字</td></tr>
            <tr><th>代码行数</th><td>约 400 行</td></tr>
          </tbody>
        </table>

        <h1 class="course-report-label course-body-label">报告正文</h1>
        <section class="course-sample-body">
          <h1>一级标题示例</h1>
          <p>标题名称、标题数量与正文内容均由学生自行确定。</p>
          <h2>二级标题示例</h2>
          <p>在编辑器工具栏选择对应标题级别，系统将按课程论文模板自动排版。</p>
          <h3>三级标题示例</h3>
          <p>正文可根据论文需要自由组织，并支持插入图片、表格与参考文献引用。</p>
        </section>
      </article>
    </div>

    <div v-else class="page-stack generic-template-preview">
      <article class="a4-preview" :style="pageStyle">
        <header
          v-if="model.format.header.enabled"
          class="paper-header"
          :style="{ textAlign: model.format.header.alignment }"
        >{{ model.format.header.text }}</header>
        <section class="cover">
          <p>学术论文</p>
          <h1>{{ title || '论文题目示例' }}</h1>
          <dl>
            <dt>学　　院</dt><dd>示例学院</dd>
            <dt>学生姓名</dt><dd>张同学</dd>
            <dt>完成日期</dt><dd>2026 年 7 月</dd>
          </dl>
        </section>
        <section class="sample-body">
          <h1 :style="headingStyle(1)">1 研究背景</h1>
          <p :style="{ textIndent: `${model.format.body.firstLineIndentChars}em` }">这是用于检查模板字体、字号、行距、首行缩进和页面边距的示例正文。管理员修改左侧参数后，此处会同步更新。</p>
          <h2 :style="headingStyle(2)">1.1 方法与设计</h2>
          <p :style="{ textIndent: `${model.format.body.firstLineIndentChars}em` }">系统使用结构化章节、图片、三线表与参考文献生成完整论文。</p>
          <table><thead><tr><th>指标</th><th>结果</th></tr></thead><tbody><tr><td>完整性</td><td>通过</td></tr></tbody></table>
          <h1 :style="headingStyle(1)">参考文献</h1>
          <p class="reference">[1] 示例作者. 示例文献题名[J]. 示例期刊, 2026.</p>
        </section>
        <footer
          v-if="model.format.footer.enabled"
          class="paper-footer"
          :style="{ textAlign: model.format.footer.alignment }"
        >
          {{ model.format.footer.text }}
          <span v-if="model.format.footer.pageNumber?.enabled">— {{ model.format.footer.pageNumber.startAt }} —</span>
        </footer>
      </article>
    </div>
  </div>
</template>

<style scoped>
.preview-shell {
  padding: 18px;
  overflow: auto;
  background: #d7dcd2;
  border-radius: 8px;
}

.page-stack {
  display: flex;
  width: max-content;
  min-width: 100%;
  flex-direction: column;
  align-items: center;
  gap: 10mm;
}

.a4-preview {
  position: relative;
  flex: none;
  box-sizing: border-box;
  margin: 0 auto;
  overflow: hidden;
  color: #111;
  background: #fff;
  box-shadow: 0 8px 28px rgba(0, 0, 0, 0.14);
}

.course-cover-page {
  font-family: "STFangsong", "华文仿宋", "FangSong", serif !important;
  text-align: center !important;
}

.course-watermark {
  position: absolute;
  top: 13mm;
  left: 70mm;
  z-index: 0;
  width: 70mm;
  height: 70mm;
  object-fit: contain;
  filter: grayscale(1);
  opacity: 0.28;
}

.course-cover-content {
  position: relative;
  z-index: 1;
}

.course-school-cn {
  margin: 0;
  font-family: "STXinwei", "华文新魏", "SimHei", sans-serif;
  font-size: 36pt;
  font-weight: 700;
  line-height: 1.2;
}

.course-school-en {
  margin: 1mm 0 8mm;
  font-family: "Brush Script MT", "Segoe Script", cursive;
  font-size: 22pt;
  font-weight: 700;
  line-height: 1.2;
  white-space: nowrap;
}

.course-report-name {
  margin: 0 0 12mm;
  font-family: "SimHei", "黑体", sans-serif;
  font-size: 36pt;
  font-weight: 700;
  line-height: 1.2;
}

.course-cover-fields {
  display: grid;
  grid-template-columns: 36mm 89mm;
  width: 125mm;
  margin: 0 auto;
  font-family: "STFangsong", "华文仿宋", "FangSong", serif;
  font-size: 16pt;
  font-weight: 700;
  line-height: 8mm;
  text-align: left;
}

.course-cover-fields dt {
  text-align: right;
  white-space: nowrap;
}

.course-cover-fields dd {
  min-width: 0;
  margin: 0;
  overflow: hidden;
  border-bottom: 0.35mm solid #111;
  text-align: center;
  white-space: nowrap;
}

.course-review-box {
  position: relative;
  width: 184mm;
  height: 102mm;
  margin: 5mm auto 0;
  border: 0.35mm solid #333;
  font-family: "STSong", "宋体", serif;
  font-size: 12pt;
  font-weight: 400;
  line-height: 1.5;
  text-align: left;
}

.course-review-comment {
  position: absolute;
  top: 2mm;
  left: 2mm;
}

.course-review-result {
  position: absolute;
  left: 52mm;
  bottom: 17mm;
  font-weight: 700;
}

.course-review-signature {
  position: absolute;
  left: 50mm;
  bottom: 5mm;
  font-weight: 700;
}

.course-review-date {
  position: absolute;
  right: 45mm;
  bottom: 5mm;
  font-weight: 700;
}

.course-content-page {
  font-family: "STSong", "宋体", serif !important;
  font-size: 12pt !important;
  line-height: 18pt !important;
  text-align: justify !important;
}

.course-report-label {
  margin: 0 0 3mm;
  font-family: "STSong", "宋体", serif;
  font-size: 16pt;
  font-weight: 700;
  line-height: 24pt;
  text-align: center;
}

.course-summary-table {
  width: 100%;
  margin: 0;
  border-collapse: collapse;
  font-family: "STSong", "宋体", serif;
  font-size: 12pt;
  line-height: 18pt;
}

.course-summary-table th,
.course-summary-table td {
  padding: 2mm;
  border: 0.35mm solid #333;
}

.course-summary-table th {
  width: 40%;
  font-weight: 700;
  text-align: left;
}

.course-body-label {
  margin-top: 20mm;
  margin-bottom: 10mm;
}

.course-sample-body h1 {
  margin: 6pt 0;
  font-family: "STSong", "宋体", serif;
  font-size: 16pt;
  font-weight: 700;
  line-height: 24pt;
}

.course-sample-body h2 {
  margin: 10pt 0 4pt;
  font-family: "STSong", "宋体", serif;
  font-size: 14pt;
  font-weight: 700;
  line-height: 21pt;
}

.course-sample-body h3 {
  margin: 8pt 0 4pt;
  font-family: "STSong", "宋体", serif;
  font-size: 12pt;
  font-weight: 700;
  line-height: 18pt;
}

.course-sample-body p {
  margin: 4pt 0;
  text-indent: 0;
}

.course-sample-body ul {
  margin: 2pt 0;
  padding-left: 42.5pt;
}

.course-sample-body li {
  margin: 2pt 0;
}

.course-data-table {
  width: 100%;
  margin: 6pt 0 12pt;
  border-collapse: collapse;
  font-size: 10pt;
  line-height: 15pt;
}

.course-data-table th,
.course-data-table td {
  padding: 1mm 2mm;
  border: 0;
}

.course-data-table th {
  background: #d9e2f3;
  font-weight: 700;
  text-align: left;
}

.paper-header {
  position: absolute;
  top: 10px;
  right: 40px;
  left: 40px;
  padding-bottom: 5px;
  border-bottom: 1px solid #aaa;
  font-size: 9pt;
}

.cover {
  min-height: 175mm;
  padding-top: 30mm;
  text-align: center;
}

.cover > p {
  letter-spacing: 0.4em;
}

.cover h1 {
  margin: 35mm 0;
  font-size: 24pt;
}

.cover dl {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 12px;
  width: 110mm;
  margin: auto;
  text-align: left;
}

.cover dt {
  text-align: right;
}

.cover dd {
  margin: 0;
  border-bottom: 1px solid #333;
}

.sample-body p {
  margin: 10px 0;
}

.sample-body table {
  width: 100%;
  margin: 18px 0;
  border-top: 2px solid;
  border-bottom: 2px solid;
  border-collapse: collapse;
}

.sample-body th {
  border-bottom: 1px solid;
}

.sample-body th,
.sample-body td {
  padding: 6px;
  text-align: center;
}

.reference {
  padding-left: 2em;
  text-indent: -2em;
}

.paper-footer {
  position: absolute;
  right: 40px;
  bottom: 10px;
  left: 40px;
  padding-top: 5px;
  border-top: 1px solid #aaa;
  font-size: 9pt;
}
</style>
