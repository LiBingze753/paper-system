package com.papergen.dto;

import java.util.List;
import java.util.Map;

public class PaperDetailResponse {
    private Map<String, Object> paper;
    private Map<String, Object> snapshot;
    private Map<String, Object> content;
    private List<Map<String, Object>> annotations;
    private List<Map<String, Object>> reviews;
    private List<Map<String, Object>> statusLogs;
    private List<Map<String, Object>> timeline;

    public Map<String, Object> getPaper() { return paper; }
    public void setPaper(Map<String, Object> paper) { this.paper = paper; }
    public Map<String, Object> getSnapshot() { return snapshot; }
    public void setSnapshot(Map<String, Object> snapshot) { this.snapshot = snapshot; }
    public Map<String, Object> getContent() { return content; }
    public void setContent(Map<String, Object> content) { this.content = content; }
    public List<Map<String, Object>> getAnnotations() { return annotations; }
    public void setAnnotations(List<Map<String, Object>> annotations) { this.annotations = annotations; }
    public List<Map<String, Object>> getReviews() { return reviews; }
    public void setReviews(List<Map<String, Object>> reviews) { this.reviews = reviews; }
    public List<Map<String, Object>> getStatusLogs() { return statusLogs; }
    public void setStatusLogs(List<Map<String, Object>> statusLogs) { this.statusLogs = statusLogs; }
    public List<Map<String, Object>> getTimeline() { return timeline; }
    public void setTimeline(List<Map<String, Object>> timeline) { this.timeline = timeline; }
}
