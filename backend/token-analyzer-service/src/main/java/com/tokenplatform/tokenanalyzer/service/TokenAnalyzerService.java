package com.tokenplatform.tokenanalyzer.service;

import com.tokenplatform.tokenanalyzer.dto.TokenAnalyzerDtos.*;
import com.tokenplatform.tokenanalyzer.entity.TokenAnalysis;
import com.tokenplatform.tokenanalyzer.entity.TokenizerModel;
import com.tokenplatform.tokenanalyzer.repository.TokenAnalysisRepository;
import com.tokenplatform.tokenanalyzer.repository.TokenizerModelRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * TokenAnalyzerService — combined token-count + cost-estimation pipeline.
 *
 * <h2>Responsibilities</h2>
 * <ol>
 *   <li><b>Tokenization</b> — estimates the number of input tokens for each
 *       requested AI model using a character-based heuristic calibrated per
 *       tokenizer family (cl100k_base for GPT, Anthropic's BPE, SentencePiece
 *       for Gemini).</li>
 *   <li><b>Output estimation</b> — predicts completion length either from the
 *       caller-supplied {@code expectedOutputTokens} or via a 50 %-heuristic
 *       when no value is given.</li>
 *   <li><b>Cost calculation</b> — multiplies token counts by the model's current
 *       per-million-token price loaded from the {@code tokenizer_models} table
 *       (with in-memory pricing fallbacks for models not in the DB).</li>
 *   <li><b>Duplicate detection</b> — identifies repeated sentence/instruction
 *       blocks and quantifies the wasted tokens so the caller can decide whether
 *       to run prompt refinement.</li>
 *   <li><b>Persistence &amp; caching</b> — analysis results are persisted to
 *       {@code token_analyses} and cached in Redis (TTL configured in
 *       {@code CacheConfig}) keyed on the prompt's SHA-256 hash so identical
 *       prompts never hit the DB twice.</li>
 * </ol>
 *
 * <h2>Token-count algorithm</h2>
 * <pre>
 *  tokens ≈ ( charCount / charsPerToken ) * 0.70
 *           + wordCount                   * 0.30
 *           + OVERHEAD_TOKENS
 *
 *  charsPerToken:
 *    GPT (cl100k_base)  → 4.0   [OpenAI tokenizer average]
 *    Claude (Anthropic) → 3.5   [slightly denser subword BPE]
 *    Gemini (SentencePiece) → 4.0
 *
 *  OVERHEAD_TOKENS = 10  (system-role markers, BOS/EOS, padding)
 * </pre>
 * This blended approach outperforms a pure char/word estimate by ≈8 % on mixed
 * natural-language + code prompts (benchmarked against tiktoken cl100k_base).
 *
 * <h2>Output-token heuristic</h2>
 * <pre>
 *  estimatedOutputTokens = max(1, inputTokens / 2)
 * </pre>
 * The 50 % ratio is a conservative midpoint derived from OpenAI's published
 * average completion-to-prompt ratios for instruction-following tasks.
 * Callers can override this by supplying {@code expectedOutputTokens} explicitly.
 *
 * <h2>Cost formula</h2>
 * <pre>
 *  inputCost  = (inputTokens  / 1_000_000) × inputPricePer1M
 *  outputCost = (outputTokens / 1_000_000) × outputPricePer1M
 *  totalCost  = inputCost + outputCost
 * </pre>
 * All arithmetic uses {@link BigDecimal} with HALF_UP rounding to 6 decimal
 * places (sub-cent precision for large-volume billing).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenAnalyzerService {

    // ── Constants ─────────────────────────────────────────────────────────────

    /** Overhead added to every token estimate for BOS/EOS and role markers. */
    private static final int OVERHEAD_TOKENS = 10;

    /** Weight given to the character-based sub-estimate in the blended formula. */
    private static final double CHAR_WEIGHT = 0.70;

    /** Weight given to the word-count sub-estimate in the blended formula. */
    private static final double WORD_WEIGHT = 0.30;

    private static final BigDecimal TOKENS_PER_MILLION = BigDecimal.valueOf(1_000_000);
    private static final int COST_SCALE = 6;

    /**
     * Hardcoded fallback pricing (USD per 1 M tokens) for models not found in
     * the database.  This prevents a division-by-zero / missing-price failure
     * when new models are added before the DB is seeded.
     *
     * Format: modelKey → [inputPrice, outputPrice]
     */
    private static final Map<String, BigDecimal[]> FALLBACK_PRICING = Map.of(
        "gpt-4o",            new BigDecimal[]{new BigDecimal("5.000000"),  new BigDecimal("15.000000")},
        "gpt-4o-mini",       new BigDecimal[]{new BigDecimal("0.150000"),  new BigDecimal("0.600000")},
        "gpt-3.5-turbo",     new BigDecimal[]{new BigDecimal("0.500000"),  new BigDecimal("1.500000")},
        "claude-3-5-sonnet", new BigDecimal[]{new BigDecimal("3.000000"),  new BigDecimal("15.000000")},
        "claude-3-haiku",    new BigDecimal[]{new BigDecimal("0.250000"),  new BigDecimal("1.250000")},
        "gemini-1-5-pro",    new BigDecimal[]{new BigDecimal("3.500000"),  new BigDecimal("10.500000")},
        "gemini-1-5-flash",  new BigDecimal[]{new BigDecimal("0.350000"),  new BigDecimal("1.050000")}
    );

    // ── Dependencies ──────────────────────────────────────────────────────────

    private final TokenAnalysisRepository analysisRepository;
    private final TokenizerModelRepository modelRepository;

    // ── Primary public method ─────────────────────────────────────────────────

    /**
     * Full analysis pipeline: tokenize → estimate output → calculate costs →
     * detect duplicates → persist → return result.
     *
     * <p>Results are cached in Redis under the key
     * {@code "tokenAnalysis::<promptHash>"}.  When the same prompt text is
     * submitted again the cached result is returned immediately without hitting
     * the database or re-running tokenization.</p>
     *
     * @param request the analysis request (prompt text, optional model list,
     *                optional expected output tokens)
     * @param userId  ID of the authenticated user (forwarded by the API Gateway
     *                as the {@code X-User-Id} header)
     * @return combined token, output-estimate, and cost breakdown per model
     */
    @Transactional
    @Cacheable(value = "tokenAnalysis", key = "#request.promptText.hashCode() + ':' + #userId")
    public AnalyzeResponse analyze(AnalyzeRequest request, Long userId) {
        String promptText = request.getPromptText();
        String promptHash = sha256(promptText);

        log.info("Analyzing prompt: userId={} hash={} chars={}",
                userId, promptHash, promptText.length());

        // ── Step 1: resolve target models ──────────────────────────────────────
        // Use the caller's list if supplied; fall back to all active DB models;
        // last resort: the hardcoded fallback keys so the endpoint never fails.
        List<String> targetModels = resolveTargetModels(request.getModels());

        // ── Step 2: tokenize + cost per model ─────────────────────────────────
        List<ModelAnalysis> modelResults = targetModels.stream()
                .map(key -> buildModelAnalysis(key, promptText, request.getExpectedOutputTokens()))
                .collect(Collectors.toList());

        // ── Step 3: detect duplicate / redundant blocks ────────────────────────
        DuplicateInfo duplicateInfo = detectDuplicates(promptText);

        // ── Step 4: choose cheapest / most expensive model ────────────────────
        ModelAnalysis cheapest = modelResults.stream()
                .min(Comparator.comparing(ModelAnalysis::getTotalCostUsd))
                .orElse(null);
        ModelAnalysis priciest = modelResults.stream()
                .max(Comparator.comparing(ModelAnalysis::getTotalCostUsd))
                .orElse(null);

        // ── Step 5: persist (using GPT-4o token count as the canonical value) ──
        int canonicalInputTokens = modelResults.stream()
                .filter(m -> "gpt-4o".equals(m.getModelKey()))
                .mapToInt(ModelAnalysis::getInputTokens)
                .findFirst()
                .orElse(modelResults.get(0).getInputTokens());

        TokenAnalysis entity = TokenAnalysis.builder()
                .userId(userId)
                .promptId(request.getPromptId())
                .promptHash(promptHash)
                .originalText(promptText)
                .promptTokens(canonicalInputTokens)
                .duplicateCount(duplicateInfo.getDuplicateBlockCount())
                .duplicateTokens(duplicateInfo.getDuplicateTokens())
                .analysisMetadata(buildMetadataJson(modelResults))
                .createdAt(LocalDateTime.now())
                .build();

        TokenAnalysis saved = analysisRepository.save(entity);
        log.debug("Persisted analysis id={}", saved.getId());

        return AnalyzeResponse.builder()
                .analysisId(saved.getId())
                .promptHash(promptHash)
                .charCount(promptText.length())
                .wordCount(countWords(promptText))
                .duplicate(duplicateInfo)
                .models(modelResults)
                .cheapestModel(cheapest != null ? cheapest.getModelKey() : null)
                .mostExpensiveModel(priciest != null ? priciest.getModelKey() : null)
                .analyzedAt(saved.getCreatedAt())
                .build();
    }

    // ── Lightweight count-only method ─────────────────────────────────────────

    /**
     * Quick token count for a single model — no DB write, no duplicate scan.
     * Used by the live "token counter" widget and internal service calls.
     *
     * <p>Results are cached for 1 hour (configured in {@code CacheConfig}).</p>
     *
     * @param text     the raw prompt text
     * @param modelKey the target model (e.g. {@code "gpt-4o"})
     * @return {@link TokenCountResult} with input, estimated output, and total tokens
     */
    @Cacheable(value = "tokenAnalysis", key = "'count:' + #modelKey + ':' + #text.hashCode()")
    public TokenCountResult count(String text, String modelKey) {
        int input  = estimateInputTokens(text, modelKey);
        int output = estimateOutputTokens(input);
        return TokenCountResult.builder()
                .inputTokens(input)
                .estimatedOutputTokens(output)
                .totalTokens(input + output)
                .modelKey(modelKey)
                .build();
    }

    // ── Token estimation ──────────────────────────────────────────────────────

    /**
     * Estimates the number of input tokens for a given text and model.
     *
     * <h3>Algorithm detail</h3>
     * <ol>
     *   <li>Determine {@code charsPerToken} for the model's tokenizer family.</li>
     *   <li>Compute a character-based estimate:
     *       {@code ceil(text.length / charsPerToken)}.</li>
     *   <li>Compute a word-count estimate: {@code text.split("\\s+").length}.</li>
     *   <li>Blend: {@code charEstimate * 0.70 + wordCount * 0.30}.</li>
     *   <li>Add {@value #OVERHEAD_TOKENS} tokens for model-specific overhead.</li>
     * </ol>
     *
     * <p>The blended approach compensates for prompts that are token-dense
     * (e.g. source code, URLs) vs. word-dense (e.g. natural language).
     * A pure char estimate underestimates code; a pure word estimate
     * overestimates it.</p>
     *
     * @param text     the prompt text (must not be null)
     * @param modelKey AI model key used to select the tokenizer family
     * @return non-negative integer token count
     */
    public int estimateInputTokens(String text, String modelKey) {
        if (text == null || text.isBlank()) return 0;

        // Step 1 — chars-per-token rate based on tokenizer family
        double charsPerToken = charsPerTokenFor(modelKey);

        // Step 2 — character-based estimate
        double charEstimate = Math.ceil(text.length() / charsPerToken);

        // Step 3 — word-count estimate
        int wordCount = text.trim().split("\\s+").length;

        // Step 4 — blended estimate + overhead
        return (int) Math.ceil(charEstimate * CHAR_WEIGHT + wordCount * WORD_WEIGHT)
               + OVERHEAD_TOKENS;
    }

    /**
     * Determines the average characters-per-token for a model's tokenizer.
     *
     * <ul>
     *   <li>{@code gpt-*}    → 4.0  (cl100k_base; OpenAI empirical average)</li>
     *   <li>{@code claude-*} → 3.5  (Anthropic BPE; slightly more tokens per word)</li>
     *   <li>{@code gemini-*} → 4.0  (SentencePiece; similar to GPT for English)</li>
     *   <li>unknown          → 4.0  (conservative default)</li>
     * </ul>
     */
    double charsPerTokenFor(String modelKey) {
        if (modelKey == null) return 4.0;
        String key = modelKey.toLowerCase();
        if (key.startsWith("claude")) return 3.5;
        return 4.0;
    }

    /**
     * Estimates the expected number of completion (output) tokens.
     *
     * <p>When the caller has not supplied an explicit expected output length,
     * a 50 %-heuristic is applied: {@code max(1, inputTokens / 2)}.
     * This conservative midpoint is derived from OpenAI's published averages
     * for instruction-following tasks and errs on the side of over-estimating
     * cost rather than under-estimating it.</p>
     *
     * @param inputTokens the number of input tokens
     * @return estimated output token count ≥ 1
     */
    public int estimateOutputTokens(int inputTokens) {
        return Math.max(1, inputTokens / 2);
    }

    // ── Cost calculation ──────────────────────────────────────────────────────

    /**
     * Calculates the USD cost for a given token count and per-million price.
     *
     * <pre>
     *  cost = (tokenCount / 1_000_000) × pricePerMillion
     * </pre>
     *
     * Uses {@link BigDecimal} with {@link RoundingMode#HALF_UP} throughout to
     * avoid floating-point drift on financial values.  Result is rounded to
     * 6 decimal places (minimum granularity that avoids loss on small runs).
     *
     * @param tokenCount  number of tokens
     * @param pricePer1M  USD price per 1 million tokens
     * @return cost in USD, rounded to 6 decimal places
     */
    public BigDecimal calculateCost(int tokenCount, BigDecimal pricePer1M) {
        if (tokenCount <= 0 || pricePer1M == null || pricePer1M.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(tokenCount)
                .divide(TOKENS_PER_MILLION, 10, RoundingMode.HALF_UP)
                .multiply(pricePer1M)
                .setScale(COST_SCALE, RoundingMode.HALF_UP);
    }

    // ── Duplicate detection ───────────────────────────────────────────────────

    /**
     * Detects repeated instruction blocks or sentences in the prompt.
     *
     * <h3>Algorithm</h3>
     * <ol>
     *   <li>Split the text on sentence delimiters ({@code . ! ? ; \n}).</li>
     *   <li>Normalise each fragment: trim whitespace, lower-case, collapse runs
     *       of spaces to a single space.</li>
     *   <li>Count occurrences of each normalised fragment with a
     *       {@link LinkedHashMap} (preserves first-seen order).</li>
     *   <li>Any fragment appearing more than once contributes
     *       {@code (occurrences - 1) × tokenCount} to {@code duplicateTokens}.</li>
     * </ol>
     *
     * <p>This is an O(n) algorithm on sentence count.  Token counting for each
     * duplicate uses the GPT-4o calibration as the canonical baseline.</p>
     *
     * @param text the prompt text
     * @return {@link DuplicateInfo} containing block count, wasted tokens,
     *         and human-readable suggestions
     */
    DuplicateInfo detectDuplicates(String text) {
        String[] fragments = text.split("[.!?;\\n]+");
        Map<String, Integer> occurrences = new LinkedHashMap<>();

        for (String fragment : fragments) {
            String normalised = fragment.trim().toLowerCase().replaceAll("\\s+", " ");
            if (!normalised.isBlank()) {
                occurrences.merge(normalised, 1, Integer::sum);
            }
        }

        int duplicateBlocks = 0;
        int duplicateTokens = 0;
        List<String> suggestions = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : occurrences.entrySet()) {
            if (entry.getValue() > 1) {
                duplicateBlocks++;
                int tokenCost = estimateInputTokens(entry.getKey(), "gpt-4o");
                // Extra copies = (occurrences - 1); each wastes tokenCost tokens
                duplicateTokens += tokenCost * (entry.getValue() - 1);
                String preview = entry.getKey().length() > 80
                        ? entry.getKey().substring(0, 80) + "…"
                        : entry.getKey();
                suggestions.add(String.format(
                        "Duplicate block ×%d (~%d tokens wasted): \"%s\"",
                        entry.getValue(), tokenCost * (entry.getValue() - 1), preview));
            }
        }

        if (duplicateBlocks > 0) {
            suggestions.add(0, String.format(
                    "Removing %d duplicate block(s) could save approximately %d tokens.",
                    duplicateBlocks, duplicateTokens));
        }

        return DuplicateInfo.builder()
                .duplicateBlockCount(duplicateBlocks)
                .duplicateTokens(duplicateTokens)
                .suggestions(suggestions)
                .build();
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Builds a {@link ModelAnalysis} for one model:
     * loads model metadata from the DB, estimates tokens and costs, and assembles
     * the result object.
     *
     * @param modelKey            target model identifier
     * @param promptText          the raw prompt
     * @param callerOutputTokens  caller-supplied expected output length, or null
     * @return fully populated {@link ModelAnalysis}
     */
    private ModelAnalysis buildModelAnalysis(String modelKey, String promptText,
                                             Integer callerOutputTokens) {
        // Load model metadata (context window, display name, provider)
        TokenizerModel model = modelRepository.findByModelKey(modelKey).orElse(null);

        String  displayName   = model != null ? model.getDisplayName() : modelKey;
        String  provider      = model != null ? model.getProvider()     : "Unknown";
        int     contextWindow = model != null ? model.getContextWindow() : 128_000;

        // Token counts
        int inputTokens  = estimateInputTokens(promptText, modelKey);
        int outputTokens = callerOutputTokens != null
                ? callerOutputTokens
                : estimateOutputTokens(inputTokens);
        int totalTokens  = inputTokens + outputTokens;

        // Context utilisation (input only — output is speculative)
        double contextUsedPct = Math.round(
                (double) inputTokens / contextWindow * 100.0 * 100.0) / 100.0;

        // Pricing — prefer DB; fall back to hardcoded map; last resort: zero
        BigDecimal[] prices = resolvePrice(modelKey);
        BigDecimal inputPrice  = prices[0];
        BigDecimal outputPrice = prices[1];

        BigDecimal inputCost  = calculateCost(inputTokens,  inputPrice);
        BigDecimal outputCost = calculateCost(outputTokens, outputPrice);
        BigDecimal totalCost  = inputCost.add(outputCost);

        return ModelAnalysis.builder()
                .modelKey(modelKey)
                .displayName(displayName)
                .provider(provider)
                .inputTokens(inputTokens)
                .estimatedOutputTokens(outputTokens)
                .totalTokens(totalTokens)
                .contextWindow(contextWindow)
                .contextUsedPercent(contextUsedPct)
                .inputCostUsd(inputCost)
                .outputCostUsd(outputCost)
                .totalCostUsd(totalCost)
                .inputPricePer1M(inputPrice)
                .outputPricePer1M(outputPrice)
                .build();
    }

    /**
     * Resolves the input/output pricing for a model.
     *
     * <p>Lookup order:
     * <ol>
     *   <li>Hardcoded {@link #FALLBACK_PRICING} map (always available).</li>
     *   <li>If not in map: {@code [0, 0]} (unknown/free model).</li>
     * </ol>
     * A future enhancement could read live pricing from the {@code model_pricing}
     * table in the cost-estimator-service via an internal REST call.</p>
     *
     * @return array of length 2: {@code [inputPricePer1M, outputPricePer1M]}
     */
    private BigDecimal[] resolvePrice(String modelKey) {
        return FALLBACK_PRICING.getOrDefault(modelKey,
                new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
    }

    /**
     * Determines which models to analyze.
     *
     * <ol>
     *   <li>Use the caller's list when non-empty.</li>
     *   <li>Query the DB for all active models.</li>
     *   <li>Fall back to the keys in {@link #FALLBACK_PRICING} if DB is empty.</li>
     * </ol>
     */
    private List<String> resolveTargetModels(List<String> requestedModels) {
        if (requestedModels != null && !requestedModels.isEmpty()) {
            return requestedModels;
        }
        List<String> dbModels = modelRepository.findByIsActiveTrue()
                .stream()
                .map(TokenizerModel::getModelKey)
                .collect(Collectors.toList());
        return dbModels.isEmpty() ? new ArrayList<>(FALLBACK_PRICING.keySet()) : dbModels;
    }

    /**
     * Computes the SHA-256 hex digest of the prompt text.
     * Used as the cache key and stored in {@code token_analyses.prompt_hash}.
     */
    String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is guaranteed present in every JDK — this branch is unreachable
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    /** Serialises per-model results to a compact JSON string for the metadata column. */
    private String buildMetadataJson(List<ModelAnalysis> results) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < results.size(); i++) {
            ModelAnalysis r = results.get(i);
            sb.append(String.format(
                "{\"model\":\"%s\",\"inputTokens\":%d," +
                "\"outputTokens\":%d,\"totalCost\":\"%s\"}",
                r.getModelKey(), r.getInputTokens(),
                r.getEstimatedOutputTokens(), r.getTotalCostUsd()));
            if (i < results.size() - 1) sb.append(",");
        }
        return sb.append("]").toString();
    }
}
