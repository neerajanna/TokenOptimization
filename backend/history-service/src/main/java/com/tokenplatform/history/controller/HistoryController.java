package com.tokenplatform.history.controller;

import com.tokenplatform.history.dto.HistoryDtos.*;
import com.tokenplatform.history.repository.PromptVersionRepository;
import com.tokenplatform.history.service.HistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class HistoryController {

    private final HistoryService historyService;
    private final PromptVersionRepository versionRepository;

    /**
     * GET /api/history?page=0&size=20
     * Lists ALL prompt versions created by the authenticated user, newest first.
     * Supports pagination via 'page' (0-based) and 'size' query parameters.
     *
     * Response: 200 OK — HistoryPageResponse
     */
    @GetMapping("/api/history")
    public ResponseEntity<HistoryPageResponse> listHistory(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "20") int size) {

        size = Math.min(size, 100); // cap page size at 100
        Pageable pageable = PageRequest.of(page, size);
        Page<com.tokenplatform.history.entity.PromptVersion> pageResult =
                versionRepository.findByCreatedByOrderByCreatedAtDesc(userId, pageable);

        List<VersionResponse> items = pageResult.getContent().stream()
                .map(v -> VersionResponse.builder()
                        .versionId(v.getId())
                        .promptId(v.getPromptId())
                        .versionNumber(v.getVersionNumber())
                        .contentHash(v.getContentHash())
                        .tokenCount(v.getTokenCount())
                        .label(v.getLabel())
                        .changeSummary(v.getChangeSummary())
                        .createdBy(v.getCreatedBy())
                        .source(v.getSource())
                        .createdAt(v.getCreatedAt())
                        .build())
                .toList();

        return ResponseEntity.ok(HistoryPageResponse.builder()
                .page(pageResult.getNumber())
                .size(pageResult.getSize())
                .totalElements(pageResult.getTotalElements())
                .totalPages(pageResult.getTotalPages())
                .content(items)
                .build());
    }

    @GetMapping("/api/history/prompts/{promptId}/versions")
    public ResponseEntity<List<VersionResponse>> getVersions(
            @PathVariable Long promptId,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(historyService.getVersionHistory(promptId, userId));
    }

    @GetMapping("/api/history/diff")
    public ResponseEntity<DiffResponse> getDiff(
            @RequestParam Long v1,
            @RequestParam Long v2) {
        return ResponseEntity.ok(historyService.computeDiff(v1, v2));
    }

    @PostMapping("/api/history/prompts/{promptId}/restore")
    public ResponseEntity<VersionResponse> restore(
            @PathVariable Long promptId,
            @RequestParam Long versionId,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(historyService.restoreVersion(promptId, versionId, userId));
    }

    /** Internal endpoint — called by prompt-refinement-service */
    @PostMapping("/internal/history/save")
    public ResponseEntity<VersionResponse> saveVersion(
            @RequestBody SaveVersionRequest request,
            @RequestHeader(value = "X-User-Id", required = false, defaultValue = "0") Long userId) {
        return ResponseEntity.ok(historyService.saveVersion(request, userId));
    }
}
