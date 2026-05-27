package com.tokenplatform.promptrefinement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public class RefinementDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RefinementRequest {
        @NotBlank
        private String promptText;
        private Long promptId;

        // Refinement options
        private boolean removeFiller = true;
        private boolean deduplicateInstructions = true;
        private boolean compressContext = true;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RefinementResponse {
        private Long refinementId;
        private String originalText;
        private String refinedText;
        private int originalTokens;
        private int refinedTokens;
        private int tokensSaved;
        private double savingsPercent;
        private int efficiencyScore;
        private List<SuggestionResult> suggestions;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SuggestionResult {
        private String type;            // DUPLICATE, FILLER, COMPRESSION, RESTRUCTURE
        private String description;
        private String originalText;
        private String suggestedText;
        private int tokensSaved;
    }
}
