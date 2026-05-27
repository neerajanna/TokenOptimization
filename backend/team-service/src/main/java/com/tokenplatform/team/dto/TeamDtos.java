package com.tokenplatform.team.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TeamDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateTeamRequest {
        private String name;
        private String description;
        private BigDecimal monthlyBudget;
        private Long tokenQuota;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TeamResponse {
        private Long id;
        private String name;
        private String slug;
        private String description;
        private Long ownerId;
        private BigDecimal monthlyBudget;
        private Long tokenQuota;
        private LocalDateTime createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddMemberRequest {
        private Long userId;
        private String role;  // EDITOR or VIEWER
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MemberResponse {
        private Long id;
        private Long teamId;
        private Long userId;
        private String role;
        private LocalDateTime joinedAt;
    }
}
