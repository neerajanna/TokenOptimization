package com.tokenplatform.tokenanalyzer.controller;

import com.tokenplatform.tokenanalyzer.dto.TokenAnalyzerDtos.*;
import com.tokenplatform.tokenanalyzer.service.TokenAnalyzerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for the combined token-analysis + cost-estimation pipeline.
 *
 * <h2>Endpoint summary</h2>
 * <pre>
 *  POST  /api/tokens/analyzer/analyze           — full analysis (all models)
 *  POST  /api/tokens/analyzer/analyze/{modelKey} — full analysis (one model)
 *  GET   /api/tokens/analyzer/count             — quick token count (no DB write)
 * </pre>
 *
 * <h2>Authentication</h2>
 * Every public endpoint requires the API Gateway to forward an
 * {@code X-User-Id} header containing the authenticated user's ID.
 * The gateway validates the JWT and strips the raw token before the request
 * reaches this service.
 *
 * <h2>Error responses</h2>
 * All errors follow RFC 7807 ProblemDetail format:
 * <pre>
 * {
 *   "type":   "https://tokenplatform.io/errors/validation",
 *   "title":  "Validation Failed",
 *   "status": 400,
 *   "detail": "promptText must not be blank",
 *   "timestamp": "2026-05-27T10:00:00"
 * }
 * </pre>
 */
@RestController
@RequestMapping("/api/tokens/analyzer")
@RequiredArgsConstructor
@Validated
public class TokenAnalyzerController {

    private final TokenAnalyzerService tokenAnalyzerService;

    // ── Full analysis endpoints ───────────────────────────────────────────────

    /**
     * POST /api/tokens/analyzer/analyze
     *
     * <p>Runs the full pipeline for all requested models (or all active models
     * when none are specified):
     * <ol>
     *   <li>Estimate input tokens per model.</li>
     *   <li>Estimate output tokens (caller-supplied or 50 % heuristic).</li>
     *   <li>Calculate input cost, output cost, and total cost per model.</li>
     *   <li>Detect duplicate/redundant blocks in the prompt.</li>
     *   <li>Persist the result and return it.</li>
     * </ol>
     *
     * <h3>Request</h3>
     * <pre>
     * POST /api/tokens/analyzer/analyze
     * Content-Type: application/json
     * X-User-Id: 42
     *
     * {
     *   "promptText": "Summarise the following document...",
     *   "models": ["gpt-4o", "claude-3-5-sonnet"],
     *   "expectedOutputTokens": 300
     * }
     * </pre>
     *
     * <h3>Response 200 OK</h3>
     * <pre>
     * {
     *   "analysisId": 1001,
     *   "promptHash": "3a5f...",
     *   "charCount": 412,
     *   "wordCount": 78,
     *   "duplicate": {
     *     "duplicateBlockCount": 1,
     *     "duplicateTokens": 14,
     *     "suggestions": ["Removing 1 duplicate block(s) could save approximately 14 tokens."]
     *   },
     *   "models": [
     *     {
     *       "modelKey": "gpt-4o",
     *       "inputTokens": 113,
     *       "estimatedOutputTokens": 300,
     *       "totalTokens": 413,
     *       "contextWindow": 128000,
     *       "contextUsedPercent": 0.09,
     *       "inputCostUsd": "0.000565",
     *       "outputCostUsd": "0.004500",
     *       "totalCostUsd": "0.005065",
     *       "inputPricePer1M": "5.000000",
     *       "outputPricePer1M": "15.000000"
     *     }
     *   ],
     *   "cheapestModel": "gemini-1-5-flash",
     *   "mostExpensiveModel": "gpt-4o",
     *   "analyzedAt": "2026-05-27T10:15:30"
     * }
     * </pre>
     *
     * @param request  the analysis request body
     * @param userId   authenticated user's ID (injected by the API Gateway)
     * @return 200 OK with the full {@link AnalyzeResponse}
     */
    @PostMapping("/analyze")
    public ResponseEntity<AnalyzeResponse> analyze(
            @Valid @RequestBody AnalyzeRequest request,
            @RequestHeader("X-User-Id") Long userId) {

        AnalyzeResponse response = tokenAnalyzerService.analyze(request, userId);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/tokens/analyzer/analyze/{modelKey}
     *
     * <p>Convenience endpoint for single-model analysis.  Identical to the
     * multi-model endpoint but the target model is taken from the URL path and
     * the {@code models} field in the request body is ignored.
     *
     * <h3>Example</h3>
     * <pre>
     * POST /api/tokens/analyzer/analyze/gpt-4o
     * X-User-Id: 42
     * { "promptText": "...", "expectedOutputTokens": 200 }
     * </pre>
     *
     * @param modelKey the target model, e.g. {@code gpt-4o}, {@code claude-3-haiku}
     * @param request  the analysis request body
     * @param userId   authenticated user's ID
     * @return 200 OK with analysis scoped to the single requested model
     */
    @PostMapping("/analyze/{modelKey}")
    public ResponseEntity<AnalyzeResponse> analyzeForModel(
            @PathVariable String modelKey,
            @Valid @RequestBody AnalyzeRequest request,
            @RequestHeader("X-User-Id") Long userId) {

        // Override the models list with just the path parameter
        request.setModels(java.util.List.of(modelKey));
        AnalyzeResponse response = tokenAnalyzerService.analyze(request, userId);
        return ResponseEntity.ok(response);
    }

    // ── Lightweight count endpoint ────────────────────────────────────────────

    /**
     * GET /api/tokens/analyzer/count?text=...&amp;modelKey=gpt-4o
     *
     * <p>Returns token counts for a single model without writing to the database.
     * Designed for live front-end "token counter" widgets that call this on
     * every keystroke (responses are cached in Redis).
     *
     * <h3>Parameters</h3>
     * <table>
     *   <tr><th>Name</th><th>Required</th><th>Default</th><th>Description</th></tr>
     *   <tr><td>text</td><td>yes</td><td>—</td>
     *       <td>The prompt text to count. Max 500 000 chars.</td></tr>
     *   <tr><td>modelKey</td><td>no</td><td>gpt-4o</td>
     *       <td>AI model key to use for tokenizer calibration.</td></tr>
     * </table>
     *
     * <h3>Response 200 OK</h3>
     * <pre>
     * {
     *   "inputTokens": 113,
     *   "estimatedOutputTokens": 56,
     *   "totalTokens": 169,
     *   "modelKey": "gpt-4o"
     * }
     * </pre>
     *
     * @param text     the prompt text
     * @param modelKey model to calibrate against (defaults to {@code gpt-4o})
     * @return 200 OK with {@link TokenCountResult}
     */
    @GetMapping("/count")
    public ResponseEntity<TokenCountResult> count(
            @RequestParam
            @NotBlank(message = "text must not be blank")
            @Size(max = 500_000, message = "text must not exceed 500 000 characters")
            String text,

            @RequestParam(defaultValue = "gpt-4o") String modelKey) {

        return ResponseEntity.ok(tokenAnalyzerService.count(text, modelKey));
    }
}
