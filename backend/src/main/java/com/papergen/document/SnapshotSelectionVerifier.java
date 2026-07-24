package com.papergen.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.papergen.common.BizException;
import org.springframework.stereotype.Component;

@Component
public class SnapshotSelectionVerifier {
    private static final int CONTEXT_LENGTH = 24;
    private final ObjectMapper objectMapper;

    public SnapshotSelectionVerifier(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public VerifiedSelection verify(String snapshotJson, String chapterId, int from, int to, String selectedText) {
        if (chapterId == null || chapterId.isBlank()) throw new BizException(400, "批注章节不能为空");
        JsonNode chapter = findChapter(snapshotJson, chapterId);
        String text = chapter.path("content").isTextual() ? chapter.path("content").asText() : "";
        if (from < 0 || to < from || to > text.length()) throw new BizException(400, "批注选区超出快照正文范围");
        if (from == 0 && to == 0 && (selectedText == null || selectedText.isBlank())) {
            return new VerifiedSelection(null, null, true);
        }
        if (from == to) throw new BizException(400, "请选择需要批注的正文");
        String immutableSelection = text.substring(from, to);
        if (selectedText == null || !immutableSelection.equals(selectedText)) {
            throw new BizException(400, "批注选中文本与提交快照不一致");
        }
        ObjectNode anchor = objectMapper.createObjectNode();
        anchor.put("from", from);
        anchor.put("to", to);
        anchor.put("prefix", text.substring(Math.max(0, from - CONTEXT_LENGTH), from));
        anchor.put("suffix", text.substring(to, Math.min(text.length(), to + CONTEXT_LENGTH)));
        try {
            return new VerifiedSelection(immutableSelection, objectMapper.writeValueAsString(anchor), false);
        } catch (JsonProcessingException exception) {
            throw new BizException(500, "批注锚点生成失败");
        }
    }

    private JsonNode findChapter(String snapshotJson, String chapterId) {
        try {
            JsonNode chapters = objectMapper.readTree(snapshotJson).path("chapters");
            if (chapters.isArray()) {
                for (JsonNode chapter : chapters) {
                    if (chapterId.equals(chapter.path("id").asText())) return chapter;
                }
            }
        } catch (JsonProcessingException exception) {
            throw new BizException(500, "提交快照内容损坏");
        }
        throw new BizException(400, "批注章节不属于当前提交快照");
    }

    public record VerifiedSelection(String selectedText, String anchorJson, boolean legacyChapterLevel) { }
}
