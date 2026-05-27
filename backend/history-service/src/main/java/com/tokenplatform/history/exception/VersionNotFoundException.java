package com.tokenplatform.history.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class VersionNotFoundException extends RuntimeException {

    public VersionNotFoundException(Long versionId) {
        super("Prompt version not found with id: " + versionId);
    }

    public VersionNotFoundException(Long promptId, int versionNumber) {
        super("Version " + versionNumber + " not found for prompt id: " + promptId);
    }

    public static VersionNotFoundException byId(Long id) {
        return new VersionNotFoundException(id);
    }

    public static VersionNotFoundException byPromptAndVersion(Long promptId, int versionNumber) {
        return new VersionNotFoundException(promptId, versionNumber);
    }
}
