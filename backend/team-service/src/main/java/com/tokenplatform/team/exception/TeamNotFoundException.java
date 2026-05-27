package com.tokenplatform.team.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class TeamNotFoundException extends RuntimeException {

    public TeamNotFoundException(Long teamId) {
        super("Team not found with id: " + teamId);
    }

    public TeamNotFoundException(String slug) {
        super("Team not found with slug: " + slug);
    }
}
