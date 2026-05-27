package com.tokenplatform.tokenanalyzer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public class TokenAnalysisDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalysisRequest {
        @NotBlank
        @Size(max = 500000)
        private String promptText;

        private List<String> models;  // null = analyze all models
        private Long promptId;        // optional - link to saved prompt
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalysisResponse {
        private Long analysisId;
        private String promptHash;
        private int charCount;
        private int wordCount;
        private List<ModelTokenResult> perModelResults;
        private int duplicateBlockCount;
        private int duplicateTokens;
        private List<String> suggestions;
        private LocalDateTime analyzedAt;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ModelTokenResult {
        private String modelKey;
        private int tokenCount;
        private double contextUsedPercent;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TokenCountRequest {
        private String text;
        private String modelKey;
    }

    @Data
    @AllArgsConstructor
    public static class TokenCountResponse {
        private int tokenCount;
        private String modelKey;
    }

    /** Lightweight row used in the analyses list endpoint. */
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AnalysisSummary {
        private Long analysisId;
        private String promptHash;
        private int promptTokens;
        private int duplicateCount;
        private int duplicateTokens;
        private java.time.LocalDateTime createdAt;
    }

    /** Full detail returned by GET /api/tokens/analyses/{id}. */
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AnalysisDetailResponse {
        private Long analysisId;
        private String promptHash;
        private String originalText;
        private int promptTokens;
        private int duplicateCount;
        private int duplicateTokens;
        private java.time.LocalDateTime createdAt;
    }
}
