package com.papergen.document;

import com.papergen.common.BizException;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

@Component
public class PdfPaperRenderer {
    private final XhtmlPaperRenderer xhtmlRenderer;
    private final Path storageDirectory;
    private final String cjkFontPath;

    public PdfPaperRenderer(XhtmlPaperRenderer xhtmlRenderer,
                            @Value("${paper.storage-dir:./storage}") String storageDirectory,
                            @Value("${paper.cjk-font:}") String cjkFontPath) {
        this.xhtmlRenderer = xhtmlRenderer;
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
        this.cjkFontPath = cjkFontPath == null ? "" : cjkFontPath.trim();
    }

    public byte[] render(PaperDocumentModel model) {
        Path font = configuredFont();
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            String xhtml = prepareXhtml(model);
            PdfRendererBuilder builder = new PdfRendererBuilder();
            registerFonts(builder, font);
            builder.useFastMode();
            builder.withHtmlContent(xhtml, null);
            builder.toStream(output);
            builder.run();
            return output.toByteArray();
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BizException(500, "PDF 导出失败");
        }
    }

    String prepareXhtml(PaperDocumentModel model) {
        return embedImages(xhtmlRenderer.render(model), model);
    }

    private Path configuredFont() {
        if (cjkFontPath.isBlank()) {
            for (String candidate : List.of(
                    "C:/Windows/Fonts/simhei.ttf",
                    "C:/Windows/Fonts/Deng.ttf",
                    "C:/Windows/Fonts/NotoSerifSC-VF.ttf",
                    "C:/Windows/Fonts/NotoSansSC-VF.ttf",
                    "/usr/share/fonts/opentype/noto/NotoSerifCJK-Regular.ttc",
                    "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc")) {
                Path font = Path.of(candidate);
                if (Files.isRegularFile(font) && Files.isReadable(font)) return font;
            }
            throw new BizException(500, "未找到可用的 PDF 中文字体，请配置 PAPER_CJK_FONT");
        }
        Path font = Path.of(cjkFontPath).toAbsolutePath().normalize();
        if (!Files.isRegularFile(font) || !Files.isReadable(font)) {
            throw new BizException(500, "PDF 中文字体文件不存在或不可读");
        }
        return font;
    }

    private void registerFonts(PdfRendererBuilder builder, Path fallback) {
        builder.useFont(fallback.toFile(), "PaperCJK");
        for (FontRegistration registration : List.of(
                new FontRegistration("C:/Windows/Fonts/STXINWEI.TTF", "STXINWEI"),
                new FontRegistration("C:/Windows/Fonts/STFANGSO.TTF", "STFANGSO"),
                new FontRegistration("C:/Windows/Fonts/STSONG.TTF", "STSONG"),
                new FontRegistration("C:/Windows/Fonts/simhei.ttf", "simhei"),
                new FontRegistration("C:/Windows/Fonts/BRUSHSCI.TTF", "BRUSHSCI"),
                new FontRegistration("C:/Windows/Fonts/times.ttf", "times"))) {
            Path path = Path.of(registration.path());
            if (Files.isRegularFile(path) && Files.isReadable(path)) {
                builder.useFont(path.toFile(), registration.family());
            }
        }
        Path latin = detectedLatinFont();
        if (latin != null) builder.useFont(latin.toFile(), "PaperLatin");
    }

    private Path detectedLatinFont() {
        for (String candidate : List.of(
                "C:/Windows/Fonts/times.ttf",
                "/usr/share/fonts/truetype/liberation2/LiberationSerif-Regular.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf")) {
            Path font = Path.of(candidate);
            if (Files.isRegularFile(font) && Files.isReadable(font)) return font;
        }
        return null;
    }

    private record FontRegistration(String path, String family) { }

    private String embedImages(String xhtml, PaperDocumentModel model) {
        String rendered = xhtml;
        for (PaperDocumentModel.ResourceItem resource : model.resources()) {
            String marker = "paper-resource:" + resource.id();
            if (!rendered.contains(marker)) continue;
            rendered = rendered.replace(marker, dataUri(resource));
        }
        if (rendered.contains("paper-resource:")) throw new BizException(500, "论文图片资源不存在");
        return rendered;
    }

    private String dataUri(PaperDocumentModel.ResourceItem resource) {
        if (!"image/png".equalsIgnoreCase(resource.mimeType())
                && !"image/jpeg".equalsIgnoreCase(resource.mimeType())
                && !"image/jpg".equalsIgnoreCase(resource.mimeType())) {
            throw new BizException(500, "论文包含不支持的图片格式");
        }
        Path path = resolveStoragePath(resource.storageKey());
        if (!Files.isRegularFile(path)) throw new BizException(500, "论文图片文件不存在");
        try {
            return "data:" + resource.mimeType() + ";base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(path));
        } catch (IOException exception) {
            throw new BizException(500, "论文图片读取失败");
        }
    }

    private Path resolveStoragePath(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) throw new BizException(500, "论文图片存储信息不完整");
        Path path = storageDirectory.resolve(storageKey).normalize();
        if (!path.startsWith(storageDirectory)) throw new BizException(500, "论文图片存储路径不合法");
        return path;
    }
}
