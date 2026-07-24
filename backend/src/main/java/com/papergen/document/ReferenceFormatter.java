package com.papergen.document;

import com.papergen.entity.Reference;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class ReferenceFormatter {
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("J", "J"), Map.entry("M", "M"), Map.entry("A_C", "A"),
            Map.entry("D", "D"), Map.entry("R", "R"), Map.entry("P", "P"),
            Map.entry("S", "S"), Map.entry("N", "N"), Map.entry("DB_OL", "DB/OL"),
            Map.entry("DB_MT", "DB/MT"), Map.entry("M_CD", "M/CD"),
            Map.entry("CP_DK", "CP/DK"), Map.entry("J_OL", "J/OL"),
            Map.entry("EB_OL", "EB/OL"));
    private static final Set<String> ONLINE = Set.of("DB_OL", "DB_MT", "M_CD", "CP_DK", "J_OL", "EB_OL");

    public String format(Reference reference) {
        String type = normalizeType(reference.getReferenceType());
        StringBuilder value = new StringBuilder(clean(reference.getAuthors()))
                .append(". ").append(clean(reference.getTitle()))
                .append('[').append(LABELS.get(type)).append("].");
        if ("M".equals(type)) {
            appendBook(value, reference);
        } else if ("A_C".equals(type)) {
            appendProceedings(value, reference);
        } else if (ONLINE.contains(type)) {
            appendOnline(value, reference);
        } else {
            appendSerial(value, reference);
        }
        if (has(reference.getDoi())) value.append(" DOI: ").append(clean(reference.getDoi())).append('.');
        return oneTerminalPeriod(value.toString());
    }

    private void appendProceedings(StringBuilder value, Reference reference) {
        if (has(reference.getSource())) value.append(' ').append(clean(reference.getSource())).append("[C]");
        if (has(reference.getPublicationPlace()) || has(reference.getPublisher())) {
            value.append(". ");
            if (has(reference.getPublicationPlace())) value.append(clean(reference.getPublicationPlace()));
            if (has(reference.getPublicationPlace()) && has(reference.getPublisher())) value.append(": ");
            if (has(reference.getPublisher())) value.append(clean(reference.getPublisher()));
        }
        if (reference.getPublicationYear() != null) value.append(", ").append(reference.getPublicationYear());
        if (has(reference.getPages())) value.append(": ").append(clean(reference.getPages()));
        value.append('.');
    }

    private void appendBook(StringBuilder value, Reference reference) {
        if (has(reference.getPublicationPlace()) || has(reference.getPublisher())) {
            value.append(' ');
            if (has(reference.getPublicationPlace())) value.append(clean(reference.getPublicationPlace()));
            if (has(reference.getPublicationPlace()) && has(reference.getPublisher())) value.append(": ");
            if (has(reference.getPublisher())) value.append(clean(reference.getPublisher()));
        }
        if (reference.getPublicationYear() != null) {
            value.append(has(reference.getPublicationPlace()) || has(reference.getPublisher()) ? ", " : " ")
                    .append(reference.getPublicationYear());
        }
        value.append('.');
    }

    private void appendOnline(StringBuilder value, Reference reference) {
        if (has(reference.getSource())) value.append(' ').append(clean(reference.getSource())).append('.');
        if (has(reference.getUrl())) value.append(' ').append(clean(reference.getUrl()));
        if (has(reference.getAccessedDate())) value.append(" [").append(clean(reference.getAccessedDate())).append(']');
        value.append('.');
    }

    private void appendSerial(StringBuilder value, Reference reference) {
        if (has(reference.getSource())) value.append(' ').append(clean(reference.getSource()));
        if (reference.getPublicationYear() != null) value.append(", ").append(reference.getPublicationYear());
        if (has(reference.getVolume())) value.append(", ").append(clean(reference.getVolume()));
        if (has(reference.getIssueNo())) value.append('(').append(clean(reference.getIssueNo())).append(')');
        if (has(reference.getPages())) value.append(": ").append(clean(reference.getPages()));
        value.append('.');
    }

    public String normalizeType(String value) {
        String normalized = has(value) ? value.trim().toUpperCase().replace('/', '_') : "J";
        return LABELS.containsKey(normalized) ? normalized : "J";
    }

    private static boolean has(String value) { return value != null && !value.isBlank(); }
    private static String clean(String value) { return value == null ? "" : value.trim().replaceAll("[.。]+$", ""); }
    private static String oneTerminalPeriod(String value) { return value.replaceAll("[.。]+$", "") + "."; }
}
