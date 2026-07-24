package com.papergen.document;

public class RichDocumentValidationException extends RuntimeException {
    public RichDocumentValidationException(String message) {
        super(message);
    }

    public RichDocumentValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
