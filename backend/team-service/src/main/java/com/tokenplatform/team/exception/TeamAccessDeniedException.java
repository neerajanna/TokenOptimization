package com.tokenplatform.team.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class TeamAccessDeniedException extends RuntimeException {

    public TeamAccessDeniedException(Long userId, Long teamId, String requiredRole) {
        super(String.format("User %d does not have role %s in team %d", userId, requiredRole, teamId));
    }

    public static TeamAccessDeniedException notMember(Long userId, Long teamId) {
        return new TeamAccessDeniedException(userId, teamId, "MEMBER");
    }

    public static TeamAccessDeniedException notOwner(Long userId, Long teamId) {
        return new TeamAccessDeniedException(userId, teamId, "OWNER");
    }

    public static TeamAccessDeniedException notEditor(Long userId, Long teamId) {
        return new TeamAccessDeniedException(userId, teamId, "EDITOR");
    }
}
