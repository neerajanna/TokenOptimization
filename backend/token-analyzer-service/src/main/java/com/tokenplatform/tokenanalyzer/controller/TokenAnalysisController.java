package com.tokenplatform.tokenanalyzer.controller;

import com.tokenplatform.tokenanalyzer.dto.TokenAnalysisDtos.*;
import com.tokenplatform.tokenanalyzer.exception.AnalysisException;
import com.tokenplatform.tokenanalyzer.repository.TokenAnalysisRepository;
import com.tokenplatform.tokenanalyzer.service.TokenAnalysisService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class TokenAnalysisController {

    private final TokenAnalysisService tokenAnalysisService;
    private final TokenAnalysisRepository analysisRepository;

    // ── Public endpoints (routed by API Gateway) ──────────────

    /**
     * POST /api/tokens/analyze
     * Tokenize a prompt across one or more AI models.
     * Detects duplicates and suggests optimisations.
     *
     * Request:  { promptText, models[], promptId? }
     * Response: { analysisId, promptHash, charCount, wordCount,
     *             perModelResults[], duplicateBlockCount,
     *             duplicateTokens, suggestions[] }
     * Status:   200 OK | 400 Bad Request | 422 Unprocessable Entity
     */
    @PostMapping("/api/tokens/analyze")
    public ResponseEntity<AnalysisResponse> analyze(
            @Valid @RequestBody AnalysisRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        if (request.getPromptText() == null || request.getPromptText().isBlank()) {
            throw AnalysisException.emptyPrompt();
        }
        return ResponseEntity.ok(tokenAnalysisService.analyzePrompt(request, userId));
    }

    /**
     * GET /api/tokens/analyses
     * List all token analyses for the authenticated user, newest first.
     *
     * Response: [ { analysisId, promptHash, promptTokens, duplicateCount,
     *               duplicateTokens, createdAt } ]
     * Status:   200 OK
     */
    @GetMapping("/api/tokens/analyses")
    public ResponseEntity<List<AnalysisSummary>> listAnalyses(
            @RequestHeader("X-User-Id") Long userId) {
        List<AnalysisSummary> summaries = analysisRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(a -> new AnalysisSummary(
                        a.getId(), a.getPromptHash(), a.getPromptTokens(),
                        a.getDuplicateCount(), a.getDuplicateTokens(), a.getCreatedAt()))
                .toList();
        return ResponseEntity.ok(summaries);
    }

    /**
     * GET /api/tokens/analyses/{analysisId}
     * Retrieve a single analysis by ID (ownership is enforced).
     *
     * Response: { analysisId, promptHash, originalText, promptTokens, ... }
     * Status:   200 OK | 404 Not Found | 403 Forbidden
     */
    @GetMapping("/api/tokens/analyses/{analysisId}")
    public ResponseEntity<AnalysisDetailResponse> getAnalysis(
            @PathVariable Long analysisId,
            @RequestHeader("X-User-Id") Long userId) {
        return analysisRepository.findById(analysisId)
                .filter(a -> a.getUserId().equals(userId))
                .map(a -> ResponseEntity.ok(new AnalysisDetailResponse(
                        a.getId(), a.getPromptHash(), a.getOriginalText(),
                        a.getPromptTokens(), a.getDuplicateCount(),
                        a.getDuplicateTokens(), a.getCreatedAt())))
                .orElseThrow(() -> new AnalysisException(
                        "Analysis not found or not accessible: " + analysisId));
    }

    // ── Internal endpoints (service-to-service only) ──────────

    /**
     * POST /internal/tokens/count
     * Count tokens for a given text + model key. Used by cost-estimator and
     * prompt-refinement services. Not exposed through the API Gateway.
     *
     * Request:  { text, modelKey }
     * Response: { tokenCount, modelKey }
     * Status:   200 OK
     */
    @PostMapping("/internal/tokens/count")
    public ResponseEntity<TokenCountResponse> countTokens(
            @RequestBody TokenCountRequest request) {
        int count = tokenAnalysisService.estimateTokenCount(
                request.getText(),
                request.getModelKey() != null ? request.getModelKey() : "gpt-4o"
        );
        return ResponseEntity.ok(new TokenCountResponse(count, request.getModelKey()));
    }
}
