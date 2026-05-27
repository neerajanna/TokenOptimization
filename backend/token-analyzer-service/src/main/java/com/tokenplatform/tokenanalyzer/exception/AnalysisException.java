package com.tokenplatform.tokenanalyzer.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class AnalysisException extends RuntimeException {

    public AnalysisException(String message) {
        super(message);
    }

    public AnalysisException(String message, Throwable cause) {
        super(message, cause);
    }

    public static AnalysisException emptyPrompt() {
        return new AnalysisException("Prompt text must not be empty");
    }

    public static AnalysisException modelNotSupported(String modelKey) {
        return new AnalysisException("Model not supported for tokenization: " + modelKey);
    }
}
