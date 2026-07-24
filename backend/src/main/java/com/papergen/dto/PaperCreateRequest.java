package com.papergen.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class PaperCreateRequest {
    @NotBlank(message = "论文题目不能为空")
    @Size(max = 200, message = "论文题目不能超过200字")
    private String title;
    @NotNull(message = "必须选择模板")
    private Long templateId;
    private Long teacherId;
    private String titleEn;
    private String majorName;
    private String studentNumber;
    private String gradeName;
    @Size(max = 200, message = "courseName cannot exceed 200 characters")
    private String courseName;
    @Size(max = 32, message = "academicYear cannot exceed 32 characters")
    private String academicYear;
    @Size(max = 16, message = "semester cannot exceed 16 characters")
    private String semester;
    private String workType;
    private Integer completionYear;
    private Integer completionMonth;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public Long getTeacherId() { return teacherId; }
    public void setTeacherId(Long teacherId) { this.teacherId = teacherId; }
    public String getTitleEn() { return titleEn; }
    public void setTitleEn(String titleEn) { this.titleEn = titleEn; }
    public String getMajorName() { return majorName; }
    public void setMajorName(String majorName) { this.majorName = majorName; }
    public String getStudentNumber() { return studentNumber; }
    public void setStudentNumber(String studentNumber) { this.studentNumber = studentNumber; }
    public String getGradeName() { return gradeName; }
    public void setGradeName(String gradeName) { this.gradeName = gradeName; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }
    public String getSemester() { return semester; }
    public void setSemester(String semester) { this.semester = semester; }
    public String getWorkType() { return workType; }
    public void setWorkType(String workType) { this.workType = workType; }
    public Integer getCompletionYear() { return completionYear; }
    public void setCompletionYear(Integer completionYear) { this.completionYear = completionYear; }
    public Integer getCompletionMonth() { return completionMonth; }
    public void setCompletionMonth(Integer completionMonth) { this.completionMonth = completionMonth; }
}
