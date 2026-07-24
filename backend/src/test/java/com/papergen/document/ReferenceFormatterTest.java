package com.papergen.document;

import com.papergen.entity.Reference;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReferenceFormatterTest {
    private final ReferenceFormatter formatter = new ReferenceFormatter();

    @Test
    void formatsJournalWithItsDocumentTypeAndOneTerminalPeriod() {
        Reference reference = reference("J");
        reference.setSource("经济研究");
        reference.setPublicationYear(2026);
        reference.setVolume("61");
        reference.setIssueNo("2");
        reference.setPages("1-20");

        assertThat(formatter.format(reference))
                .isEqualTo("张三. 数字经济研究[J]. 经济研究, 2026, 61(2): 1-20.");
    }

    @Test
    void formatsBookAndOnlineDatabaseWithRequiredLabels() {
        Reference book = reference("M");
        book.setPublicationPlace("北京");
        book.setPublisher("中国人民大学出版社");
        book.setPublicationYear(2025);
        assertThat(formatter.format(book))
                .isEqualTo("张三. 数字经济研究[M]. 北京: 中国人民大学出版社, 2025.");

        Reference online = reference("DB_OL");
        online.setUrl("https://example.edu/data");
        online.setAccessedDate("2026-07-23");
        assertThat(formatter.format(online))
                .isEqualTo("张三. 数字经济研究[DB/OL]. https://example.edu/data [2026-07-23].");
    }

    @Test
    void formatsProceedingsPaperWithBothContributionAndProceedingsLabels() {
        Reference reference = reference("A_C");
        reference.setSource("数字教育论文集");
        reference.setPublicationPlace("成都");
        reference.setPublisher("西南财经大学出版社");
        reference.setPublicationYear(2026);
        reference.setPages("20-30");

        assertThat(formatter.format(reference))
                .isEqualTo("张三. 数字经济研究[A]. 数字教育论文集[C]. 成都: 西南财经大学出版社, 2026: 20-30.");
    }

    private Reference reference(String type) {
        Reference reference = new Reference();
        reference.setAuthors("张三");
        reference.setTitle("数字经济研究");
        reference.setReferenceType(type);
        return reference;
    }
}
