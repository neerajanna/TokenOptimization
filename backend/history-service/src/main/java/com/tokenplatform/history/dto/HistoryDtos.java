package com.tokenplatform.history.dto;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

public class HistoryDtos {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SaveVersionRequest {
        private Long promptId;
        private String content;
        private Integer tokenCount;
        private String label;
        private String changeSummary;
        private String source;  // MANUAL, REFINEMENT, RESTORE
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VersionResponse {
        private Long versionId;
        private Long promptId;
        private int versionNumber;
        private String contentHash;
        private Integer tokenCount;
        private String label;
        private String changeSummary;
        private Long createdBy;
        private String source;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DiffResponse {
        private Long versionId1;
        private int versionNumber1;
        private Long versionId2;
        private int versionNumber2;
        private List<DiffLine> diff;
        private int tokenDelta;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DiffLine {
        private String type;   // ADDED, REMOVED, UNCHANGED
        private String content;
    }

    /**
     * Paginated response for GET /api/history
     * Lists all prompt versions created by the authenticated user.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoryPageResponse {
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;
        private List<VersionResponse> content;
    }
}
