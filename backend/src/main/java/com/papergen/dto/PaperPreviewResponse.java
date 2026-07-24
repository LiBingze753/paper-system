package com.papergen.dto;

import com.papergen.document.TemplateFormat;

import java.util.List;

public record PaperPreviewResponse(String xhtml, TemplateFormat.Page page, List<Long> resourceIds) { }
