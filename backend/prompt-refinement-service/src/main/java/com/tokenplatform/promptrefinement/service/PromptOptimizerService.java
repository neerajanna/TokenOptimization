package com.tokenplatform.promptrefinement.service;

import com.tokenplatform.promptrefinement.client.TokenAnalyzerClient;
import com.tokenplatform.promptrefinement.dto.PromptOptimizerDtos.*;
import com.tokenplatform.promptrefinement.entity.OptimizationHistory;
import com.tokenplatform.promptrefinement.repository.OptimizationHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * PromptOptimizerService — five-phase prompt optimization pipeline.
 *
 * <h2>Pipeline overview</h2>
 * <pre>
 *  Input text
 *      │
 *      ▼  Phase 1: REDUNDANCY
 *      │   Detect and collapse intra-sentence redundant modifiers.
 *      │   "Explain in detail with complete detailed explanation"
 *      │    → "Explain thoroughly"
 *      │
 *      ▼  Phase 2: FILLER
 *      │   Strip phrases with no semantic payload.
 *      │   "Please note that the system will restart"
 *      │    → "The system will restart"
 *      │
 *      ▼  Phase 3: DEDUPLICATION
 *      │   Remove sentences that appear more than once (normalised comparison).
 *      │   Preserves first occurrence; removes subsequent copies.
 *      │
 *      ▼  Phase 4: COMPRESSION
 *      │   Replace verbose multi-word constructs with concise equivalents.
 *      │   "due to the fact that" → "because"
 *      │   "in the event that"    → "if"
 *      │
 *      ▼  Phase 5: RESTRUCTURE
 *      │   Convert multi-sentence instruction paragraphs to bullet points.
 *      │   "First do X. Then do Y. Finally do Z."
 *      │    → "• Do X\n• Do Y\n• Do Z"
 *      │
 *      ▼
 *  Optimized text + metrics
 * </pre>
 *
 * <h2>Token savings calculation</h2>
 * <pre>
 *  savingsPercent = ((originalTokens - optimizedTokens) / originalTokens) × 100
 * </pre>
 * Token counts are obtained from the token-analyzer-service via
 * {@link TokenAnalyzerClient}.  A local character-based fallback is used
 * when the client is unavailable.
 *
 * <h2>Intent preservation score</h2>
 * Content words (tokens longer than 3 chars, not stop words) are extracted
 * from the original prompt.  The score is the percentage of those words that
 * still appear in the optimized output.  A score of 100 means every meaningful
 * word survived; 0 means none survived.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PromptOptimizerService {

    private final TokenAnalyzerClient tokenAnalyzerClient;
    private final OptimizationHistoryRepository optimizationHistoryRepository;

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 1 — Redundancy: lookup tables
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Groups of synonymous modifiers/qualifiers.
     *
     * <p>When two or more members of the same group appear within a single
     * sentence, they are collapsed to the group's canonical representative
     * (the first element of each list).</p>
     *
     * <p>This handles the canonical example:</p>
     * <pre>
     *   "Explain in detail with complete detailed explanation"
     *          ─────────────────────────────────────────────
     *   All underlined terms belong to the THOROUGH group.
     *   After collapsing → "Explain thoroughly"
     * </pre>
     */
    private static final List<List<String>> REDUNDANCY_SYNONYM_GROUPS = List.of(
        // THOROUGH — completeness/depth qualifiers
        List.of("thoroughly", "in detail", "in full detail", "in complete detail",
                "with complete detail", "complete detailed", "comprehensively",
                "exhaustively", "in depth", "with full explanation",
                "with complete explanation", "with detailed explanation",
                "detailed explanation", "complete explanation", "thorough explanation"),

        // BRIEF — brevity qualifiers
        List.of("briefly", "in brief", "in short", "concisely", "succinctly",
                "in a few words", "in summary"),

        // IMMEDIATE — urgency qualifiers
        List.of("immediately", "right away", "at once", "without delay",
                "as soon as possible", "instantly", "promptly"),

        // CLEAR — clarity qualifiers
        List.of("clearly", "obviously", "evidently", "apparently",
                "self-evidently", "plainly"),

        // CAREFUL — care/attention qualifiers
        List.of("carefully", "attentively", "diligently", "meticulously",
                "with care", "with attention", "with due care"),

        // ACCURATE — precision qualifiers
        List.of("accurately", "precisely", "exactly", "correctly",
                "with precision", "with accuracy")
    );

    /**
     * Exact pleonasm map: verbose phrase → single concise replacement.
     *
     * <p>Pleonasms are phrases where one word logically includes the meaning
     * of the other, making the combination redundant by definition.</p>
     *
     * <p>Entries are sorted longest-first so that more specific patterns are
     * applied before shorter overlapping ones.</p>
     */
    private static final LinkedHashMap<String, String> PLEONASM_MAP;
    static {
        PLEONASM_MAP = new LinkedHashMap<>();
        // Stacked intensifiers
        PLEONASM_MAP.put("completely and totally",    "completely");
        PLEONASM_MAP.put("thoroughly and completely", "thoroughly");
        PLEONASM_MAP.put("detailed and comprehensive","comprehensive");
        PLEONASM_MAP.put("thorough and complete",     "thorough");
        PLEONASM_MAP.put("clear and obvious",         "clear");
        PLEONASM_MAP.put("true and accurate",         "accurate");
        PLEONASM_MAP.put("full and complete",         "complete");
        PLEONASM_MAP.put("each and every",            "every");
        PLEONASM_MAP.put("any and all",               "all");
        PLEONASM_MAP.put("first and foremost",        "first");
        PLEONASM_MAP.put("various and sundry",        "various");
        // Double-adverb intensifiers
        PLEONASM_MAP.put("very very",                 "very");
        PLEONASM_MAP.put("really very",               "very");
        PLEONASM_MAP.put("totally completely",        "completely");
        PLEONASM_MAP.put("absolutely completely",     "completely");
        PLEONASM_MAP.put("very extremely",            "extremely");
        // Logical pleonasms (one word implies the other)
        PLEONASM_MAP.put("past history",              "history");
        PLEONASM_MAP.put("future plans",              "plans");
        PLEONASM_MAP.put("end result",                "result");
        PLEONASM_MAP.put("actual fact",               "fact");
        PLEONASM_MAP.put("free gift",                 "gift");
        PLEONASM_MAP.put("added bonus",               "bonus");
        PLEONASM_MAP.put("unexpected surprise",       "surprise");
        PLEONASM_MAP.put("basic fundamentals",        "fundamentals");
        PLEONASM_MAP.put("exact same",                "same");
        PLEONASM_MAP.put("new innovation",            "innovation");
        PLEONASM_MAP.put("advance planning",          "planning");
        PLEONASM_MAP.put("close proximity",           "proximity");
        PLEONASM_MAP.put("general consensus",         "consensus");
        PLEONASM_MAP.put("sudden crisis",             "crisis");
        PLEONASM_MAP.put("completely finish",         "finish");
        PLEONASM_MAP.put("completely eliminate",      "eliminate");
        PLEONASM_MAP.put("completely destroy",        "destroy");
        PLEONASM_MAP.put("very unique",               "unique");
        PLEONASM_MAP.put("most unique",               "unique");
        PLEONASM_MAP.put("most perfect",              "perfect");
        PLEONASM_MAP.put("quite unique",              "unique");
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 2 — Filler: phrases with no semantic payload
    // ═════════════════════════════════════════════════════════════════════════

    private static final List<String> FILLER_PHRASES = List.of(
            "please note that",        "it is important to note that",
            "it is worth noting that", "it should be noted that",
            "it is important to",      "make sure that",
            "keep in mind that",       "keep in mind",
            "as mentioned above",      "as stated before",
            "as previously mentioned", "as noted earlier",
            "as we discussed",         "needless to say",
            "it goes without saying",  "it is obvious that",
            "in order to",             "for the purpose of",
            "with regard to",          "with respect to",
            "in terms of",             "in relation to",
            "basically",               "essentially",
            "generally speaking",      "in general terms",
            "at the end of the day",   "when all is said and done",
            "the fact of the matter is",
            "it is clear that",        "obviously"
    );

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 4 — Verbosity compression rules
    // ═════════════════════════════════════════════════════════════════════════

    /** Sorted longest-first to prevent partial matches shadowing full ones. */
    private static final LinkedHashMap<String, String> VERBOSITY_RULES;
    static {
        VERBOSITY_RULES = new LinkedHashMap<>();
        VERBOSITY_RULES.put("due to the fact that",          "because");
        VERBOSITY_RULES.put("for the reason that",           "because");
        VERBOSITY_RULES.put("in the event that",             "if");
        VERBOSITY_RULES.put("in the event of",               "if");
        VERBOSITY_RULES.put("in spite of the fact that",     "although");
        VERBOSITY_RULES.put("regardless of the fact that",   "although");
        VERBOSITY_RULES.put("at this point in time",         "now");
        VERBOSITY_RULES.put("at the present time",           "currently");
        VERBOSITY_RULES.put("at the current time",           "currently");
        VERBOSITY_RULES.put("on a daily basis",              "daily");
        VERBOSITY_RULES.put("on a regular basis",            "regularly");
        VERBOSITY_RULES.put("in the process of",             "while");
        VERBOSITY_RULES.put("is able to",                    "can");
        VERBOSITY_RULES.put("are able to",                   "can");
        VERBOSITY_RULES.put("was able to",                   "could");
        VERBOSITY_RULES.put("were able to",                  "could");
        VERBOSITY_RULES.put("has the ability to",            "can");
        VERBOSITY_RULES.put("have the ability to",           "can");
        VERBOSITY_RULES.put("make a decision",               "decide");
        VERBOSITY_RULES.put("make a recommendation",         "recommend");
        VERBOSITY_RULES.put("make an adjustment",            "adjust");
        VERBOSITY_RULES.put("provide a description of",      "describe");
        VERBOSITY_RULES.put("provide a summary of",          "summarise");
        VERBOSITY_RULES.put("provide an explanation of",     "explain");
        VERBOSITY_RULES.put("conduct an analysis of",        "analyse");
        VERBOSITY_RULES.put("perform an analysis of",        "analyse");
        VERBOSITY_RULES.put("take into consideration",       "consider");
        VERBOSITY_RULES.put("take into account",             "consider");
        VERBOSITY_RULES.put("a large number of",             "many");
        VERBOSITY_RULES.put("a large amount of",             "much");
        VERBOSITY_RULES.put("a small number of",             "few");
        VERBOSITY_RULES.put("a majority of",                 "most");
        VERBOSITY_RULES.put("the majority of",               "most");
        VERBOSITY_RULES.put("in close proximity to",         "near");
        VERBOSITY_RULES.put("in proximity to",               "near");
        VERBOSITY_RULES.put("prior to",                      "before");
        VERBOSITY_RULES.put("subsequent to",                 "after");
        VERBOSITY_RULES.put("in addition to",                "besides");
        VERBOSITY_RULES.put("with the exception of",         "except");
        VERBOSITY_RULES.put("in accordance with",            "per");
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 5 — Restructure: transition-word markers
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Sentence-initial words that signal list-like enumeration.
     * A paragraph with 3+ sentences starting with these triggers restructuring.
     */
    private static final Set<String> LIST_TRANSITION_WORDS = Set.of(
            "first", "second", "third", "fourth", "fifth",
            "firstly", "secondly", "thirdly",
            "then", "next", "after that", "following that",
            "also", "additionally", "furthermore", "moreover",
            "in addition", "besides", "likewise",
            "finally", "lastly", "last", "ultimately"
    );

    /**
     * Minimum number of sentences in a paragraph to trigger list restructuring.
     */
    private static final int MIN_SENTENCES_FOR_LIST = 3;

    /**
     * Minimum average sentence length (words) to consider a paragraph
     * as a candidate for restructuring (avoids converting short Q&A prompts).
     */
    private static final int MIN_AVG_WORDS_PER_SENTENCE = 6;

    // ═════════════════════════════════════════════════════════════════════════
    // Stop words excluded from intent preservation scoring
    // ═════════════════════════════════════════════════════════════════════════

    private static final Set<String> STOP_WORDS = Set.of(
            "the","a","an","and","or","but","in","on","at","to","for","of","with",
            "by","from","up","as","is","are","was","were","be","been","have","has",
            "had","do","does","did","will","would","shall","should","may","might",
            "must","can","could","that","this","these","those","it","its","itself",
            "i","you","he","she","we","they","me","him","her","us","them","my","your",
            "his","our","their","what","which","who","when","where","how","why","not"
    );

    // ═════════════════════════════════════════════════════════════════════════
    // Main entry point
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Runs the full five-phase optimization pipeline on the given prompt text.
     *
     * <p>Each phase is applied only when the corresponding flag in
     * {@link OptimizeRequest} is {@code true}.  The text output of each phase
     * becomes the input to the next, so phases interact cumulatively.
     * A {@link OptimizationStep} record is emitted for every phase, whether or
     * not it made any change ({@code applied=false} when no-op).</p>
     *
     * @param request the optimization request with flags and prompt text
     * @param userId  authenticated user's ID
     * @return full optimization result including per-phase audit trail
     */
    @Transactional
    public OptimizationResponse optimize(OptimizeRequest request, Long userId) {
        String original = request.getPromptText();
        String model    = request.getTargetModel();

        log.info("Optimizing prompt: userId={} chars={} model={}", userId, original.length(), model);

        int originalTokens = countTokens(original, model);

        String   working      = original;
        List<OptimizationStep>  steps       = new ArrayList<>();
        List<RedundancyDetail>  redundancies = new ArrayList<>();

        // ── Phase 1: Redundant modifier removal ───────────────────────────────
        if (request.isRemoveRedundancy()) {
            RedundancyResult r = removeRedundantModifiers(working, model);
            redundancies.addAll(r.details());
            steps.add(OptimizationStep.builder()
                    .phase("REDUNDANCY")
                    .description(String.format(
                            "Collapsed %d redundant modifier group(s) and %d pleonasm(s)",
                            r.synonymGroupHits(), r.pleonasmHits()))
                    .before(working)
                    .after(r.text())
                    .tokensSaved(r.tokensSaved())
                    .changeCount(r.synonymGroupHits() + r.pleonasmHits())
                    .applied(r.tokensSaved() > 0)
                    .build());
            working = r.text();
        }

        // ── Phase 2: Filler removal ────────────────────────────────────────────
        if (request.isRemoveFiller()) {
            FillerResult f = removeFiller(working, model);
            steps.add(OptimizationStep.builder()
                    .phase("FILLER")
                    .description(String.format("Removed %d filler phrase(s)", f.removedCount()))
                    .before(working)
                    .after(f.text())
                    .tokensSaved(f.tokensSaved())
                    .changeCount(f.removedCount())
                    .applied(f.removedCount() > 0)
                    .build());
            working = f.text();
        }

        // ── Phase 3: Deduplication ─────────────────────────────────────────────
        if (request.isDeduplicateInstructions()) {
            DeduplicationResult d = deduplicateSentences(working, model);
            steps.add(OptimizationStep.builder()
                    .phase("DEDUPLICATION")
                    .description(String.format("Removed %d duplicate sentence(s)", d.removedCount()))
                    .before(working)
                    .after(d.text())
                    .tokensSaved(d.tokensSaved())
                    .changeCount(d.removedCount())
                    .applied(d.removedCount() > 0)
                    .build());
            working = d.text();
        }

        // ── Phase 4: Verbosity compression ────────────────────────────────────
        if (request.isCompressVerbosity()) {
            CompressionResult c = compressVerbosity(working, model);
            steps.add(OptimizationStep.builder()
                    .phase("COMPRESSION")
                    .description(String.format("Applied %d verbosity-compression rule(s)", c.rulesApplied()))
                    .before(working)
                    .after(c.text())
                    .tokensSaved(c.tokensSaved())
                    .changeCount(c.rulesApplied())
                    .applied(c.rulesApplied() > 0)
                    .build());
            working = c.text();
        }

        // ── Phase 5: Paragraph → structured list ──────────────────────────────
        if (request.isRestructureAsList()) {
            RestructureResult rs = restructureParagraphsToPoints(working, model);
            steps.add(OptimizationStep.builder()
                    .phase("RESTRUCTURE")
                    .description(String.format(
                            "Restructured %d paragraph(s) into %d bullet point(s)",
                            rs.paragraphsRestructured(), rs.totalBullets()))
                    .before(working)
                    .after(rs.text())
                    .tokensSaved(rs.tokensSaved())
                    .changeCount(rs.paragraphsRestructured())
                    .applied(rs.paragraphsRestructured() > 0)
                    .build());
            working = rs.text();
        }

        // ── Finalize metrics ──────────────────────────────────────────────────
        int optimizedTokens = countTokens(working, model);
        int tokensSaved     = originalTokens - optimizedTokens;
        BigDecimal savings  = calculateSavingsPercent(originalTokens, optimizedTokens);
        int intentScore     = calculateIntentPreservationScore(original, working);

        log.info("Optimization complete: userId={} originalTokens={} optimizedTokens={} savings={}%",
                userId, originalTokens, optimizedTokens, savings);

        // ── Persist to optimization_history ───────────────────────────────────
        OptimizationHistory historyEntry = OptimizationHistory.builder()
                .userId(userId)
                .promptId(request.getPromptId())
                .actionType(OptimizationHistory.ActionType.REFINE)
                .beforeTokens(originalTokens)
                .afterTokens(optimizedTokens)
                .savingsPercent(savings)
                .modelKey(model)
                .notes(String.format("%d phases applied, intent score %d%%", steps.size(), intentScore))
                .build();
        OptimizationHistory saved = optimizationHistoryRepository.save(historyEntry);

        return OptimizationResponse.builder()
                .optimizationId(saved.getId())
                .originalText(original)
                .optimizedText(working)
                .originalTokens(originalTokens)
                .optimizedTokens(optimizedTokens)
                .tokensSaved(tokensSaved)
                .savingsPercent(savings)
                .intentPreservationScore(intentScore)
                .steps(steps)
                .redundanciesFound(redundancies)
                .analyzedAt(LocalDateTime.now())
                .build();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 1 — Remove redundant modifiers
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Detects and collapses redundant modifiers within each sentence.
     *
     * <h3>Algorithm</h3>
     * <ol>
     *   <li><b>Pleonasm pass</b> — scan for exact multi-word pleonasms from
     *       {@link #PLEONASM_MAP} (longest first) and replace them inline.</li>
     *   <li><b>Synonym-group pass</b> — for each sentence, check how many
     *       members of each {@link #REDUNDANCY_SYNONYM_GROUPS} group appear.
     *       When 2+ members are present, keep only the canonical representative
     *       (first list element) and remove all others.</li>
     * </ol>
     *
     * <h3>Example</h3>
     * <pre>
     *  Input:  "Explain in detail with complete detailed explanation of the API."
     *  Step 1: Pleonasm pass finds nothing.
     *  Step 2: Synonym-group pass: sentence contains "in detail",
     *          "complete detailed", "detailed explanation" — all in THOROUGH group.
     *          → removes all, inserts canonical "thoroughly"
     *  Output: "Explain thoroughly the API."
     * </pre>
     *
     * @param text  text entering this phase
     * @param model model key for token counting
     */
    RedundancyResult removeRedundantModifiers(String text, String model) {
        List<RedundancyDetail> details      = new ArrayList<>();
        int pleonasmHits     = 0;
        int synonymGroupHits = 0;
        String result = text;

        // ── Step 1: Pleonasm pass (exact phrase replacement) ──────────────────
        for (Map.Entry<String, String> entry : PLEONASM_MAP.entrySet()) {
            String verbose   = entry.getKey();
            String concise   = entry.getValue();
            Pattern pattern  = Pattern.compile("(?i)\\b" + Pattern.quote(verbose) + "\\b");
            Matcher matcher  = pattern.matcher(result);

            if (matcher.find()) {
                String before = result;
                result = matcher.replaceAll(concise);
                int saved = estimateTokensSaved(verbose, concise);
                details.add(RedundancyDetail.builder()
                        .originalPhrase(verbose)
                        .replacedWith(concise)
                        .reason("Pleonasm: \"" + verbose + "\" is logically redundant")
                        .tokensSaved(saved)
                        .build());
                pleonasmHits++;
                log.debug("Pleonasm replaced: [{}] → [{}]", verbose, concise);
            }
        }

        // ── Step 2: Synonym-group pass (sentence-level) ───────────────────────
        String[] sentences = result.split("(?<=[.!?])\\s+");
        StringBuilder rebuilt = new StringBuilder();

        for (String sentence : sentences) {
            String processed = applySynonymGroupCollapsing(sentence, details);
            if (!processed.equals(sentence)) synonymGroupHits++;
            rebuilt.append(processed);
            if (!processed.endsWith(".") && !processed.endsWith("!") && !processed.endsWith("?")) {
                rebuilt.append(".");
            }
            rebuilt.append(" ");
        }

        result = rebuilt.toString().trim();
        result = normalise(result);

        int tokensSaved = estimateTokensSaved(text, result);
        return new RedundancyResult(result, pleonasmHits, synonymGroupHits, tokensSaved, details);
    }

    /**
     * For a single sentence, finds all synonym groups that have 2+ members
     * present and replaces all occurrences with the canonical (first) member.
     *
     * <h3>Example</h3>
     * <pre>
     *  Sentence: "Explain in detail with complete detailed explanation"
     *  THOROUGH group members found: "in detail", "complete detailed",
     *                                "detailed explanation"  (3 matches)
     *  Action: remove all three, insert canonical "thoroughly"
     *  Result: "Explain thoroughly"
     * </pre>
     */
    private String applySynonymGroupCollapsing(String sentence, List<RedundancyDetail> details) {
        String lower    = sentence.toLowerCase();
        String working  = sentence;

        for (List<String> group : REDUNDANCY_SYNONYM_GROUPS) {
            String canonical = group.get(0);         // e.g. "thoroughly"
            List<String> found = new ArrayList<>();  // group members found in this sentence

            for (String member : group) {
                if (lower.contains(member.toLowerCase())) {
                    found.add(member);
                }
            }

            // Need at least 2 group members to constitute a redundancy
            if (found.size() >= 2) {
                // Remove all found members (longest first to avoid partial-match shadowing)
                found.sort(Comparator.comparingInt(String::length).reversed());
                for (String member : found) {
                    working = working.replaceAll("(?i)\\b" + Pattern.quote(member) + "\\b", "");
                }
                // Inject canonical representative once (after the verb, if detectable)
                working = injectCanonical(working, canonical);
                working = normalise(working);

                details.add(RedundancyDetail.builder()
                        .originalPhrase(String.join(", ", found))
                        .replacedWith(canonical)
                        .reason(String.format(
                                "Stacked synonymous modifiers: [%s] all belong to '%s' group",
                                String.join(", ", found), canonical))
                        .tokensSaved(estimateTokensSaved(String.join(" ", found), canonical))
                        .build());
                log.debug("Synonym group collapsed: [{}] → [{}]", found, canonical);
            }
        }

        return working;
    }

    /**
     * Injects the canonical representative after the first action verb in the
     * sentence, or appends it at the end when no verb can be found.
     *
     * <p>Example: "Explain  the API." + "thoroughly" → "Explain thoroughly the API."</p>
     */
    private String injectCanonical(String sentence, String canonical) {
        // Try to insert after the first word (assumed to be the verb for imperative sentences)
        String trimmed = sentence.trim().replaceAll("\\s{2,}", " ");
        int firstSpace = trimmed.indexOf(' ');
        if (firstSpace > 0) {
            String firstWord = trimmed.substring(0, firstSpace);
            String rest      = trimmed.substring(firstSpace).trim();
            // Avoid double-injection: don't add if canonical already present
            if (!rest.toLowerCase().contains(canonical.toLowerCase())) {
                return firstWord + " " + canonical + " " + rest;
            }
        }
        // Fallback: append to end
        if (!trimmed.toLowerCase().contains(canonical.toLowerCase())) {
            return trimmed + " " + canonical;
        }
        return trimmed;
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 2 — Remove filler phrases
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Removes semantically empty filler phrases from the text.
     *
     * <h3>Algorithm</h3>
     * <ol>
     *   <li>Scan each filler phrase case-insensitively.</li>
     *   <li>Remove the phrase; strip any orphaned comma or leading whitespace.</li>
     *   <li>Collapse multiple spaces left behind.</li>
     * </ol>
     *
     * <h3>Example</h3>
     * <pre>
     *  Input:  "Please note that the system will restart every 24 hours."
     *  Output: "The system will restart every 24 hours."
     * </pre>
     *
     * <h3>Why intent is preserved</h3>
     * Filler phrases are discourse markers and hedges, not content.
     * Removing "please note that" does not alter the factual payload of the
     * sentence; only its politeness register changes.
     */
    FillerResult removeFiller(String text, String model) {
        String result = text;
        int removed = 0;

        for (String phrase : FILLER_PHRASES) {
            // Match the phrase at word boundaries, optionally followed by a comma
            Pattern p = Pattern.compile(
                    "(?i)\\b" + Pattern.quote(phrase) + "[,]?\\s*");
            Matcher m = p.matcher(result);
            if (m.find()) {
                result = m.replaceAll("");
                removed++;
            }
        }

        result = capitalizeFirstLetter(normalise(result));
        int saved = estimateTokensSaved(text, result);
        return new FillerResult(result, removed, saved);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 3 — Deduplicate sentences
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Removes sentences that appear more than once in the text.
     *
     * <h3>Algorithm</h3>
     * <ol>
     *   <li>Split on sentence-terminal punctuation ({@code . ! ? ;}).</li>
     *   <li>Normalise each fragment: lowercase, strip punctuation,
     *       collapse whitespace → canonical key.</li>
     *   <li>Track first-seen order in a {@link LinkedHashMap}.</li>
     *   <li>Reconstruct output from unique entries only.</li>
     * </ol>
     *
     * <h3>Why intent is preserved</h3>
     * Only exact or near-exact duplicates are removed.  The first occurrence
     * is always kept, so no unique instruction is lost.
     */
    DeduplicationResult deduplicateSentences(String text, String model) {
        String[] sentences  = text.split("(?<=[.!?;])\\s+");
        Map<String, String> seen = new LinkedHashMap<>();
        int removed  = 0;
        int savedLen = 0;

        for (String sentence : sentences) {
            String key = sentence.trim().toLowerCase()
                    .replaceAll("[^a-z0-9 ]", " ")
                    .replaceAll("\\s+", " ")
                    .trim();
            if (!key.isBlank()) {
                if (seen.containsKey(key)) {
                    removed++;
                    savedLen += sentence.length();
                } else {
                    seen.put(key, sentence.trim());
                }
            }
        }

        String result = String.join(" ", seen.values()).trim();
        int saved = estimateTokensSaved(text, result);
        return new DeduplicationResult(result, removed, saved);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 4 — Verbosity compression
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Replaces verbose multi-word phrases with concise single-word equivalents.
     *
     * <h3>Algorithm</h3>
     * Rules in {@link #VERBOSITY_RULES} are applied in declaration order
     * (longest patterns first).  Each rule uses a case-insensitive regex
     * bounded by word boundaries.
     *
     * <h3>Example</h3>
     * <pre>
     *  "This is happening due to the fact that the service is overloaded."
     *   → "This is happening because the service is overloaded."
     * </pre>
     */
    CompressionResult compressVerbosity(String text, String model) {
        String result  = text;
        int rulesApplied = 0;

        for (Map.Entry<String, String> rule : VERBOSITY_RULES.entrySet()) {
            String verbose  = rule.getKey();
            String concise  = rule.getValue();
            Pattern p = Pattern.compile("(?i)\\b" + Pattern.quote(verbose) + "\\b");
            Matcher m = p.matcher(result);
            if (m.find()) {
                result = m.replaceAll(concise);
                rulesApplied++;
            }
        }

        result = normalise(result);
        int saved = estimateTokensSaved(text, result);
        return new CompressionResult(result, rulesApplied, saved);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Phase 5 — Paragraph → structured list
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Converts multi-sentence instruction paragraphs into structured bullet points.
     *
     * <h3>Detection criteria</h3>
     * A paragraph is a candidate for restructuring when ALL of the following hold:
     * <ol>
     *   <li>It contains ≥ {@value #MIN_SENTENCES_FOR_LIST} sentences.</li>
     *   <li>Average sentence length ≥ {@value #MIN_AVG_WORDS_PER_SENTENCE} words
     *       (avoids converting short lists that are already fine).</li>
     *   <li>At least one sentence starts with a transition word from
     *       {@link #LIST_TRANSITION_WORDS}, OR the paragraph contains
     *       a numbered/lettered list pattern ({@code "1.", "a)", etc.}).</li>
     * </ol>
     *
     * <h3>Example</h3>
     * <pre>
     *  Input:
     *    "First load the CSV file. Then validate the schema.
     *     Additionally, handle null values. Finally generate the report."
     *
     *  Output:
     *    "• Load the CSV file.
     *     • Validate the schema.
     *     • Handle null values.
     *     • Generate the report."
     * </pre>
     *
     * <h3>Why intent is preserved</h3>
     * No content words are removed.  Only transition words that signal the list
     * structure ({@code "First", "Then", "Additionally", "Finally"}) are stripped
     * from the start of each bullet — the action itself is kept intact.
     */
    RestructureResult restructureParagraphsToPoints(String text, String model) {
        // Split into paragraphs by blank line(s)
        String[] paragraphs = text.split("\\n\\n+");
        StringBuilder output = new StringBuilder();
        int restructuredCount = 0;
        int totalBullets = 0;
        int savedLen = 0;

        for (String paragraph : paragraphs) {
            String[] sentences = splitSentences(paragraph);

            if (shouldRestructure(sentences)) {
                // Extract an optional header line (preamble before the list)
                String header = extractPreamble(sentences[0]);
                if (!header.isBlank()) {
                    output.append(header.trim()).append(":\n");
                }

                for (String sentence : sentences) {
                    String bullet = stripTransitionWord(sentence).trim();
                    if (bullet.isBlank()) continue;
                    // Ensure ends with period
                    if (!bullet.endsWith(".") && !bullet.endsWith("!") && !bullet.endsWith("?")) {
                        bullet += ".";
                    }
                    output.append("• ").append(capitalizeFirstLetter(bullet)).append("\n");
                    savedLen -= bullet.length() + 3; // net change will be measured after
                    totalBullets++;
                }
                output.append("\n");
                restructuredCount++;
            } else {
                output.append(paragraph).append("\n\n");
            }
        }

        String result = output.toString().trim();
        int saved = estimateTokensSaved(text, result);
        return new RestructureResult(result, restructuredCount, totalBullets, saved);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Token savings calculation
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Calculates the percentage of tokens saved after optimization.
     *
     * <pre>
     *  savingsPercent = max(0, (original - optimized) / original × 100)
     * </pre>
     *
     * The result is clamped to [0, 100] and rounded to 2 decimal places.
     * A value of 0 is returned when the prompt grew (rare edge case where
     * restructuring adds formatting characters).
     *
     * @param originalTokens  token count before optimization
     * @param optimizedTokens token count after optimization
     * @return savings percentage as a {@link BigDecimal}, e.g. {@code 73.33}
     */
    public BigDecimal calculateSavingsPercent(int originalTokens, int optimizedTokens) {
        if (originalTokens <= 0) return BigDecimal.ZERO;
        double raw = (double)(originalTokens - optimizedTokens) / originalTokens * 100.0;
        double clamped = Math.max(0.0, Math.min(100.0, raw));
        return BigDecimal.valueOf(clamped).setScale(2, RoundingMode.HALF_UP);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Intent preservation scoring
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Estimates how well the optimized text preserves the original intent.
     *
     * <h3>Algorithm</h3>
     * <ol>
     *   <li>Tokenise both texts into lowercase words.</li>
     *   <li>Filter out {@link #STOP_WORDS} and words shorter than 4 characters
     *       to focus on content words (nouns, verbs, adjectives).</li>
     *   <li>Score = |content words from original still in output| ÷
     *               |content words in original| × 100</li>
     * </ol>
     *
     * <h3>Interpretation</h3>
     * <ul>
     *   <li>90–100 — Excellent: all key concepts preserved</li>
     *   <li>70–89  — Good: minor concepts may be rephrased</li>
     *   <li>50–69  — Fair: some intent may be lost</li>
     *   <li>&lt;50 — Poor: significant meaning may be missing</li>
     * </ul>
     *
     * @return integer 0–100
     */
    public int calculateIntentPreservationScore(String original, String optimized) {
        Set<String> originalWords  = extractContentWords(original);
        Set<String> optimizedWords = extractContentWords(optimized);

        if (originalWords.isEmpty()) return 100;

        long preserved = originalWords.stream()
                .filter(optimizedWords::contains)
                .count();

        return (int) Math.round((double) preserved / originalWords.size() * 100.0);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ═════════════════════════════════════════════════════════════════════════

    /** Splits text into non-empty sentences on terminal punctuation. */
    private String[] splitSentences(String paragraph) {
        return Arrays.stream(paragraph.split("(?<=[.!?;])\\s+|\\n"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toArray(String[]::new);
    }

    /**
     * Determines whether a sentence array meets the restructuring criteria:
     * enough sentences, long enough on average, and contains at least one
     * transition word.
     */
    private boolean shouldRestructure(String[] sentences) {
        if (sentences.length < MIN_SENTENCES_FOR_LIST) return false;

        int totalWords = Arrays.stream(sentences)
                .mapToInt(s -> s.split("\\s+").length)
                .sum();
        int avgWords = totalWords / sentences.length;
        if (avgWords < MIN_AVG_WORDS_PER_SENTENCE) return false;

        return Arrays.stream(sentences).anyMatch(this::startsWithTransitionWord)
                || Arrays.stream(sentences).anyMatch(s -> s.matches("^\\d+[.)].+"));
    }

    private boolean startsWithTransitionWord(String sentence) {
        String lower = sentence.trim().toLowerCase();
        return LIST_TRANSITION_WORDS.stream().anyMatch(tw -> lower.startsWith(tw + " ") || lower.equals(tw));
    }

    /**
     * Extracts an optional context-setting preamble from the first sentence
     * of a would-be list paragraph.
     * E.g. "To analyse the data, you should first load the CSV" → "To analyse the data"
     */
    private String extractPreamble(String firstSentence) {
        // Heuristic: if sentence contains "you should", "you must", "you need to"
        // return the clause before that phrase as the header
        Pattern preamblePattern = Pattern.compile(
                "^(.+?),?\\s+(you should|you must|you need to|please)\\s+.+",
                Pattern.CASE_INSENSITIVE);
        Matcher m = preamblePattern.matcher(firstSentence);
        if (m.matches()) return m.group(1);
        return ""; // no extractable preamble
    }

    /**
     * Strips sentence-initial transition words (First, Then, Additionally, etc.)
     * from a candidate bullet-point sentence, leaving the core instruction.
     */
    private String stripTransitionWord(String sentence) {
        String lower = sentence.trim().toLowerCase();
        for (String tw : LIST_TRANSITION_WORDS) {
            if (lower.startsWith(tw + " ") || lower.startsWith(tw + ",")) {
                // Remove the transition word and any following comma/space
                String stripped = sentence.trim().substring(tw.length())
                        .replaceFirst("^[,\\s]+", "");
                return capitalizeFirstLetter(stripped);
            }
        }
        // Remove numbered prefixes: "1.", "2)", "a.", "b)"
        return sentence.trim().replaceFirst("^[\\da-zA-Z][.)\\-]\\s*", "");
    }

    /** Extracts lowercase content words longer than 3 chars, excluding stop words. */
    private Set<String> extractContentWords(String text) {
        return Arrays.stream(text.toLowerCase().split("[^a-z]+"))
                .filter(w -> w.length() > 3)
                .filter(w -> !STOP_WORDS.contains(w))
                .collect(Collectors.toSet());
    }

    /** Calls the token-analyzer-service; falls back to char/4 estimate. */
    private int countTokens(String text, String model) {
        try {
            return tokenAnalyzerClient.countTokens(text, model);
        } catch (Exception e) {
            log.warn("TokenAnalyzerClient unavailable — using local estimate");
            return Math.max(1, (int) Math.ceil(text.length() / 4.0));
        }
    }

    /**
     * Fast token-savings estimation without calling the remote service.
     * Used inside inner phases to avoid multiple network round-trips.
     *
     * <p>Formula: {@code max(0, (before.length - after.length) / 4)}
     * — good enough for phase-level bookkeeping.</p>
     */
    private int estimateTokensSaved(String before, String after) {
        return Math.max(0, (int) Math.ceil((before.length() - after.length()) / 4.0));
    }

    private String normalise(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s{2,}", " ");
    }

    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isBlank()) return text;
        String t = text.trim();
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Inner result records
    // ═════════════════════════════════════════════════════════════════════════

    record RedundancyResult(
            String text,
            int synonymGroupHits,
            int pleonasmHits,
            int tokensSaved,
            List<RedundancyDetail> details) {}

    record FillerResult(
            String text,
            int removedCount,
            int tokensSaved) {}

    record DeduplicationResult(
            String text,
            int removedCount,
            int tokensSaved) {}

    record CompressionResult(
            String text,
            int rulesApplied,
            int tokensSaved) {}

    record RestructureResult(
            String text,
            int paragraphsRestructured,
            int totalBullets,
            int tokensSaved) {}
}
