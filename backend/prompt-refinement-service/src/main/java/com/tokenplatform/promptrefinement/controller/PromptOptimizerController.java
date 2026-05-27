package com.tokenplatform.promptrefinement.controller;

import com.tokenplatform.promptrefinement.dto.PromptOptimizerDtos.*;
import com.tokenplatform.promptrefinement.service.PromptOptimizerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for the five-phase prompt optimizer.
 *
 * <h2>Endpoint summary</h2>
 * <pre>
 *  POST /api/prompts/optimize         — full pipeline (all five phases)
 *  POST /api/prompts/optimize/preview — dry-run (no persistence)
 * </pre>
 *
 * <h2>Authentication</h2>
 * The API Gateway validates the JWT and forwards the authenticated user's ID
 * as the {@code X-User-Id} header.  This service trusts that header without
 * re-validating the token.
 *
 * <h2>Difference from {@code /api/prompts/refine}</h2>
 * <table>
 *   <tr>
 *     <th>Feature</th>
 *     <th>/refine</th>
 *     <th>/optimize</th>
 *   </tr>
 *   <tr>
 *     <td>Filler removal</td><td>✓</td><td>✓ (extended rule set)</td>
 *   </tr>
 *   <tr>
 *     <td>Deduplication</td><td>✓</td><td>✓</td>
 *   </tr>
 *   <tr>
 *     <td>Verbosity compression</td><td>✓ (6 rules)</td><td>✓ (35 rules)</td>
 *   </tr>
 *   <tr>
 *     <td>Redundant modifier collapse</td><td>✗</td><td>✓ NEW</td>
 *   </tr>
 *   <tr>
 *     <td>Paragraph → bullet restructure</td><td>✗</td><td>✓ NEW</td>
 *   </tr>
 *   <tr>
 *     <td>Intent preservation score</td><td>✗</td><td>✓ NEW</td>
 *   </tr>
 *   <tr>
 *     <td>Per-phase before/after diff</td><td>✗</td><td>✓ NEW</td>
 *   </tr>
 * </table>
 */
@RestController
@RequestMapping("/api/prompts")
@RequiredArgsConstructor
public class PromptOptimizerController {

    private final PromptOptimizerService optimizerService;

    // ── Full optimization ─────────────────────────────────────────────────────

    /**
     * POST /api/prompts/optimize
     *
     * <p>Runs the five-phase optimization pipeline and persists the result to
     * {@code optimization_history}.  Returns a full audit trail with per-phase
     * before/after snapshots so the UI can render a diff view.</p>
     *
     * <h3>Request</h3>
     * <pre>
     * POST /api/prompts/optimize
     * Content-Type: application/json
     * X-User-Id: 42
     *
     * {
     *   "promptText": "Explain in detail with complete detailed explanation of the API.
     *                  Please note that it is important to make sure that you provide
     *                  a summary of each endpoint. First describe the request schema.
     *                  Then describe the response schema. Additionally provide error codes.
     *                  Finally list authentication requirements.",
     *   "removeRedundancy":        true,
     *   "removeFiller":            true,
     *   "deduplicateInstructions": true,
     *   "compressVerbosity":       true,
     *   "restructureAsList":       true,
     *   "targetModel":             "gpt-4o"
     * }
     * </pre>
     *
     * <h3>Response 200 OK</h3>
     * <pre>
     * {
     *   "optimizationId": 2001,
     *   "originalText":   "Explain in detail with complete...",
     *   "optimizedText":  "Explain thoroughly the API.\n• Describe the request schema.\n...",
     *   "originalTokens": 92,
     *   "optimizedTokens": 31,
     *   "tokensSaved":    61,
     *   "savingsPercent": "66.30",
     *   "intentPreservationScore": 94,
     *   "steps": [
     *     {
     *       "phase": "REDUNDANCY",
     *       "description": "Collapsed 1 redundant modifier group(s) and 0 pleonasm(s)",
     *       "before": "Explain in detail with complete detailed explanation...",
     *       "after":  "Explain thoroughly the API...",
     *       "tokensSaved": 8,
     *       "changeCount": 1,
     *       "applied": true
     *     },
     *     ...
     *   ],
     *   "redundanciesFound": [
     *     {
     *       "originalPhrase": "in detail, complete detailed, detailed explanation",
     *       "replacedWith":   "thoroughly",
     *       "reason":         "Stacked synonymous modifiers: [...] all belong to 'thoroughly' group",
     *       "tokensSaved":    8
     *     }
     *   ],
     *   "analyzedAt": "2026-05-27T10:15:30"
     * }
     * </pre>
     *
     * @param request  optimization options and prompt text
     * @param userId   authenticated user ID (injected by API Gateway)
     * @return 200 OK with full {@link OptimizationResponse}
     *         | 400 Bad Request (validation failure)
     */
    @PostMapping("/optimize")
    public ResponseEntity<OptimizationResponse> optimize(
            @Valid @RequestBody OptimizeRequest request,
            @RequestHeader("X-User-Id") Long userId) {

        return ResponseEntity.ok(optimizerService.optimize(request, userId));
    }

    // ── Preview (dry-run, no persistence) ─────────────────────────────────────

    /**
     * POST /api/prompts/optimize/preview
     *
     * <p>Identical to {@code /optimize} but does NOT persist the result to the
     * database.  Use this for the front-end live-preview feature (called on
     * every debounced keystroke) to avoid flooding {@code optimization_history}
     * with partial edits.</p>
     *
     * <p>Because there is no write, this endpoint does not require the
     * {@code X-User-Id} header and is safe to call before the user confirms
     * the optimization.</p>
     *
     * <h3>Request</h3>
     * Same body as {@code /optimize}.
     *
     * <h3>Response 200 OK</h3>
     * Same shape as {@code /optimize} but {@code optimizationId} is always
     * {@code null}.
     *
     * @param request optimization options and prompt text
     * @return 200 OK with a transient {@link OptimizationResponse}
     *         (optimizationId is null)
     */
    @PostMapping("/optimize/preview")
    public ResponseEntity<OptimizationResponse> preview(
            @Valid @RequestBody OptimizeRequest request) {

        // Preview runs as a system user (id = 0); result is not persisted
        OptimizationResponse result = optimizerService.optimize(request, 0L);

        // Clear the persisted id to signal this is a transient result
        OptimizationResponse preview = OptimizationResponse.builder()
                .optimizationId(null)
                .originalText(result.getOriginalText())
                .optimizedText(result.getOptimizedText())
                .originalTokens(result.getOriginalTokens())
                .optimizedTokens(result.getOptimizedTokens())
                .tokensSaved(result.getTokensSaved())
                .savingsPercent(result.getSavingsPercent())
                .intentPreservationScore(result.getIntentPreservationScore())
                .steps(result.getSteps())
                .redundanciesFound(result.getRedundanciesFound())
                .analyzedAt(result.getAnalyzedAt())
                .build();

        return ResponseEntity.ok(preview);
    }
}
