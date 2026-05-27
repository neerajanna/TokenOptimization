package com.tokenplatform.promptrefinement.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

public class TemplateDtos {

    // ── Request DTOs ──────────────────────────────────────────

    /**
     * POST /api/prompts/save-template
     * Save a reusable prompt template with optional variable placeholders.
     *
     * Validation rules:
     *   - name:    1–300 characters, required
     *   - content: 1–500 000 characters, required
     *   - category: must be one of the supported values
     *   - visibility: PRIVATE | TEAM | PUBLIC (defaults to PRIVATE)
     *   - teamId: required when visibility = TEAM
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveTemplateRequest {

        @NotBlank(message = "Template name is required")
        @Size(min = 1, max = 300, message = "Name must be 1–300 characters")
        private String name;

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        private String description;

        @NotBlank(message = "Template content is required")
        @Size(min = 1, max = 500_000, message = "Content must be 1–500 000 characters")
        private String content;

        /**
         * Supported values: GENERAL | CODE_REVIEW | SUMMARIZATION |
         *                   TRANSLATION | ANALYSIS | CLASSIFICATION
         */
        @NotBlank(message = "Category is required")
        private String category;

        /**
         * PRIVATE  — visible only to the author
         * TEAM     — visible to all members of teamId
         * PUBLIC   — visible to all platform users
         */
        @NotNull(message = "Visibility is required")
        private Visibility visibility;

        /** Required when visibility = TEAM. */
        private Long teamId;

        /** Named variable definitions for {{PLACEHOLDER}} tokens in content. */
        private List<TemplateVariableRequest> variables;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateVariableRequest {

        @NotBlank(message = "Variable key is required")
        @Pattern(regexp = "^[A-Z0-9_]+$",
                message = "Variable key must be uppercase letters, digits, or underscores")
        private String key;          // matches {{KEY}} in content

        @NotBlank(message = "Display name is required")
        private String displayName;

        private String description;
        private String defaultValue;

        private boolean required = true;
        private int sortOrder = 0;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateTemplateRequest {

        @Size(min = 1, max = 300)
        private String name;

        @Size(max = 1000)
        private String description;

        @Size(min = 1, max = 500_000)
        private String content;

        private String category;
        private Visibility visibility;
        private List<TemplateVariableRequest> variables;
    }

    // ── Response DTOs ─────────────────────────────────────────

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateResponse {
        private Long id;
        private String name;
        private String description;
        private String content;
        private String category;
        private Visibility visibility;
        private Long teamId;
        private Long userId;
        private int baseTokenCount;
        private int useCount;
        private int avgTokenCount;
        private boolean archived;
        private List<TemplateVariableResponse> variables;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TemplateVariableResponse {
        private Long id;
        private String key;
        private String displayName;
        private String description;
        private String defaultValue;
        private boolean required;
        private int sortOrder;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TemplateSummary {
        private Long id;
        private String name;
        private String category;
        private Visibility visibility;
        private int baseTokenCount;
        private int useCount;
        private LocalDateTime createdAt;
    }

    // ── Enums ─────────────────────────────────────────────────

    public enum Visibility {
        PRIVATE, TEAM, PUBLIC
    }
}
