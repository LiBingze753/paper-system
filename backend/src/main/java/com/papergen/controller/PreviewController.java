package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.document.PaperDocumentAssembler;
import com.papergen.document.PaperDocumentModel;
import com.papergen.document.XhtmlPaperRenderer;
import com.papergen.dto.PaperPreviewResponse;
import com.papergen.service.PaperCrudService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/papers")
public class PreviewController {
    private final PaperCrudService paperCrudService;
    private final PaperDocumentAssembler documentAssembler;
    private final XhtmlPaperRenderer renderer;

    public PreviewController(PaperCrudService paperCrudService,
                             PaperDocumentAssembler documentAssembler,
                             XhtmlPaperRenderer renderer) {
        this.paperCrudService = paperCrudService;
        this.documentAssembler = documentAssembler;
        this.renderer = renderer;
    }

    @GetMapping("/{paperId}/preview")
    public ApiResponse<PaperPreviewResponse> preview(@PathVariable Long paperId) {
        paperCrudService.requireVisible(paperId);
        PaperDocumentModel model = documentAssembler.assemble(paperId);
        return ApiResponse.ok(new PaperPreviewResponse(renderer.render(model), model.format().page(),
                model.resources().stream().map(PaperDocumentModel.ResourceItem::id).toList()));
    }
}
