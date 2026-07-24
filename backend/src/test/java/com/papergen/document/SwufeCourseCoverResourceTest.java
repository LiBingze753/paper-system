package com.papergen.document;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

class SwufeCourseCoverResourceTest {
    private static final String RESOURCE = "thesis/swufe-course-cover.docx";
    private static final String WORD_NS =
            "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final List<String> TOKENS = List.of(
            "{{TITLE}}",
            "{{COURSE_NAME}}",
            "{{STUDENT_NUMBER}}",
            "{{STUDENT_NAME}}",
            "{{COLLEGE_NAME}}",
            "{{GRADE_NAME}}",
            "{{MAJOR_NAME}}",
            "{{ACADEMIC_YEAR}}",
            "{{SEMESTER}}");

    @Test
    void bundledShellIsSanitizedSourceFaithfulAndContainsEveryTokenExactlyOnce() throws Exception {
        byte[] bytes;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(RESOURCE)) {
            if (input == null) {
                fail("Missing classpath resource " + RESOURCE);
                return;
            }
            bytes = input.readAllBytes();
        }

        assertThat(sha256(bytes))
                .isEqualTo("84CDADA8BDCA356415CDD4E6B9492E879A940EEB4B0F78348E27EFFE73A9C2C2");
        Map<String, byte[]> parts = unzip(bytes);
        assertThat(parts).doesNotContainKey("docProps/custom.xml");
        assertThat(parts.keySet()).filteredOn(name -> name.startsWith("word/media/"))
                .containsExactly("word/media/image1.jpeg");
        assertThat(sha256(parts.get("word/media/image1.jpeg")))
                .isEqualTo("880D16654C3714BE0124E6F454C8D4509080922E3E11C06D5E83CB6C5AB4A3B1");

        String packageXml = parts.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".xml") || entry.getKey().endsWith(".rels"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(packageXml)
                .doesNotContain("TargetMode=\"External\"", "r:link=", "a:hlinkClick",
                        "深圳二手房房价数据分析", "机器学习与数据挖掘", "42411155", "李秉泽",
                        "计算机与人工智能学院", "24级计算机科学与技术", "2025 - 2026 - 2",
                        "<Pages>10</Pages>", "<Words>425</Words>", "<Characters>467</Characters>",
                        "<TotalTime>2</TotalTime>", "WPS Office_12.1.0.26895_",
                        "F1E327BC-269C-435d-A152-05C5408002CA");

        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        var xml = factory.newDocumentBuilder().parse(
                new ByteArrayInputStream(parts.get("word/document.xml")));
        NodeList bodies = xml.getElementsByTagNameNS(WORD_NS, "body");
        assertThat(bodies.getLength()).isEqualTo(1);
        List<String> bodyChildren = new ArrayList<>();
        for (Node child = bodies.item(0).getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element) {
                bodyChildren.add(child.getLocalName());
            }
        }
        List<String> expectedChildren = new ArrayList<>();
        for (int index = 0; index < 13; index++) {
            expectedChildren.add("p");
        }
        expectedChildren.add("tbl");
        expectedChildren.add("sectPr");
        assertThat(bodyChildren).containsExactlyElementsOf(expectedChildren);

        String documentXml = new String(parts.get("word/document.xml"), StandardCharsets.UTF_8);
        for (String token : TOKENS) {
            assertThat(count(documentXml, token)).as(token).isEqualTo(1);
        }
        assertThat(count(documentXml, "<wp:anchor")).isEqualTo(5);
        assertThat(count(documentXml, "<wps:wsp")).isEqualTo(4);
        assertThat(count(documentXml, "<v:line")).isEqualTo(4);
        assertThat(count(documentXml, "<mc:AlternateContent")).isEqualTo(4);
        assertThat(count(documentXml, "<a:grayscl")).isEqualTo(1);
        assertThat(documentXml).contains("<a:lum bright=\"48000\" contrast=\"-34000\"");

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            var section = document.getDocument().getBody().getSectPr();
            assertThat(section.getPgSz().getW()).isEqualTo(BigInteger.valueOf(11906));
            assertThat(section.getPgSz().getH()).isEqualTo(BigInteger.valueOf(16838));
            assertThat(section.getPgMar().getTop()).isEqualTo(BigInteger.valueOf(1134));
            assertThat(section.getPgMar().getRight()).isEqualTo(BigInteger.valueOf(1797));
            assertThat(section.getPgMar().getBottom()).isEqualTo(BigInteger.valueOf(244));
            assertThat(section.getPgMar().getLeft()).isEqualTo(BigInteger.valueOf(1797));
            assertThat(section.getPgMar().getHeader()).isEqualTo(BigInteger.valueOf(851));
            assertThat(section.getPgMar().getFooter()).isEqualTo(BigInteger.valueOf(992));
            assertThat(section.getDocGrid().getLinePitch()).isEqualTo(BigInteger.valueOf(312));
            assertThat(document.getHeaderList()).isEmpty();
            assertThat(document.getFooterList()).isEmpty();
            assertThat(document.getTables()).singleElement().satisfies(table ->
                    assertThat(table.getText().replaceAll("\\s+", ""))
                            .contains("评语", "得分", "评阅教师签字"));
        }
    }

    private static Map<String, byte[]> unzip(byte[] bytes) throws Exception {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    parts.put(entry.getName(), input.readAllBytes());
                }
            }
        }
        return parts;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().withUpperCase().formatHex(
                MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static int count(String value, String needle) {
        int result = 0;
        for (int index = value.indexOf(needle); index >= 0; index = value.indexOf(needle, index + needle.length())) {
            result++;
        }
        return result;
    }
}
