package com.tokenplatform.promptrefinement.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class RefinementException extends RuntimeException {

    public RefinementException(String message) {
        super(message);
    }

    public RefinementException(String message, Throwable cause) {
        super(message, cause);
    }

    public static RefinementException emptyPrompt() {
        return new RefinementException("Prompt text must not be empty for refinement");
    }

    public static RefinementException noOptionsSelected() {
        return new RefinementException(
                "At least one refinement option must be selected (dedup, compress, or removeFiller)");
    }
}
