package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SnapshotSelectionVerifierTest {
    private final SnapshotSelectionVerifier verifier = new SnapshotSelectionVerifier(new ObjectMapper());
    private final String snapshot = """
            {"chapters":[{"id":12,"title":"引言","content":"第一段正文。第二段结论。",
            "contentJson":"{\\\"type\\\":\\\"doc\\\"}"}]}
            """;

    @Test
    void verifiesSelectedTextAgainstImmutableSnapshotAndBuildsCanonicalAnchor() {
        SnapshotSelectionVerifier.VerifiedSelection result = verifier.verify(snapshot, "12", 6, 11, "第二段结论");

        assertEquals("第二段结论", result.selectedText());
        assertThat(result.anchorJson()).contains("\"from\":6", "\"to\":11", "第一段正文");
        assertThat(result.legacyChapterLevel()).isFalse();
    }

    @Test
    void rejectsOutOfBoundsAndForgedSelectedText() {
        BizException bounds = assertThrows(BizException.class,
                () -> verifier.verify(snapshot, "12", 0, 999, "伪造"));
        BizException forged = assertThrows(BizException.class,
                () -> verifier.verify(snapshot, "12", 0, 3, "伪造"));

        assertEquals(400, bounds.getCode());
        assertEquals(400, forged.getCode());
    }

    @Test
    void acceptsLegacyZeroRangeAsChapterLevelAnnotation() {
        SnapshotSelectionVerifier.VerifiedSelection result = verifier.verify(snapshot, "12", 0, 0, null);

        assertThat(result.legacyChapterLevel()).isTrue();
        assertThat(result.selectedText()).isNull();
        assertThat(result.anchorJson()).isNull();
    }
}
