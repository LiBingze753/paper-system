package com.papergen.dto;

import com.papergen.entity.Paper;
import jakarta.persistence.Column;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaperMetadataValidationTest {
    @Test
    void acceptsNullAndApprovedBoundaryLengthsForCreateAndUpdateRequests() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            PaperCreateRequest create = validCreate();
            PaperUpdateRequest update = validUpdate();

            assertThat(validator.validate(create)).isEmpty();
            assertThat(validator.validate(update)).isEmpty();

            create.setCourseName("c".repeat(200));
            create.setAcademicYear("y".repeat(32));
            create.setSemester("s".repeat(16));
            update.setCourseName("c".repeat(200));
            update.setAcademicYear("y".repeat(32));
            update.setSemester("s".repeat(16));

            assertThat(validator.validate(create)).isEmpty();
            assertThat(validator.validate(update)).isEmpty();
        }
    }

    @Test
    void rejectsMetadataBeyondApprovedLimitsForCreateAndUpdateRequests() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            PaperCreateRequest create = validCreate();
            create.setCourseName("c".repeat(201));
            create.setAcademicYear("y".repeat(33));
            create.setSemester("s".repeat(17));
            PaperUpdateRequest update = validUpdate();
            update.setCourseName("c".repeat(201));
            update.setAcademicYear("y".repeat(33));
            update.setSemester("s".repeat(17));

            assertThat(validator.validate(create))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactlyInAnyOrder("courseName", "academicYear", "semester");
            assertThat(validator.validate(update))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactlyInAnyOrder("courseName", "academicYear", "semester");
        }
    }

    @Test
    void entityColumnLengthsMatchTheApprovedPersistenceContract() throws Exception {
        assertThat(columnLength("courseName")).isEqualTo(200);
        assertThat(columnLength("academicYear")).isEqualTo(32);
        assertThat(columnLength("semester")).isEqualTo(16);
    }

    private static PaperCreateRequest validCreate() {
        PaperCreateRequest request = new PaperCreateRequest();
        request.setTitle("Course paper");
        request.setTemplateId(1L);
        return request;
    }

    private static PaperUpdateRequest validUpdate() {
        PaperUpdateRequest request = new PaperUpdateRequest();
        request.setTitle("Course paper");
        request.setLockVersion(0);
        return request;
    }

    private static int columnLength(String fieldName) throws Exception {
        return Paper.class.getDeclaredField(fieldName).getAnnotation(Column.class).length();
    }
}
