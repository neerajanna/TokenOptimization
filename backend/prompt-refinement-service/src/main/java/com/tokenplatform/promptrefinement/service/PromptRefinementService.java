package com.tokenplatform.promptrefinement.service;

import com.tokenplatform.promptrefinement.client.TokenAnalyzerClient;
import com.tokenplatform.promptrefinement.dto.RefinementDtos.*;
import com.tokenplatform.promptrefinement.entity.PromptRefinement;
import com.tokenplatform.promptrefinement.entity.RefinementSuggestion;
import com.tokenplatform.promptrefinement.repository.PromptRefinementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PromptRefinementService {

    private final PromptRefinementRepository refinementRepository;
    private final TokenAnalyzerClient tokenAnalyzerClient;

    private static final Set<String> FILLER_PHRASES = Set.of(
            "please note that", "it is important to", "make sure that", "keep in mind",
            "as mentioned above", "as stated before", "as previously mentioned",
            "in order to", "for the purpose of", "with regard to", "with respect to",
            "it should be noted", "needless to say", "it goes without saying",
            "basically", "essentially", "generally speaking", "in general terms"
    );

    @Transactional
    public RefinementResponse refinePrompt(RefinementRequest request, Long userId) {
        String original = request.getPromptText();
        int originalTokens = tokenAnalyzerClient.countTokens(original, "gpt-4o");

        List<SuggestionResult> suggestions = new ArrayList<>();
        String working = original;

        // Step 1: Remove filler phrases
        if (request.isRemoveFiller()) {
            FillerResult filler = removeFiller(working);
            working = filler.text();
            if (filler.removedCount() > 0) {
                suggestions.add(SuggestionResult.builder()
                        .type("FILLER")
                        .description(String.format("Removed %d filler phrase(s)", filler.removedCount()))
                        .tokensSaved(filler.tokensSaved())
                        .build());
            }
        }

        // Step 2: Remove duplicate instruction blocks
        if (request.isDeduplicateInstructions()) {
            DeduplicationResult dedup = deduplicateInstructions(working);
            working = dedup.text();
            if (dedup.removedCount() > 0) {
                suggestions.add(SuggestionResult.builder()
                        .type("DUPLICATE")
                        .description(String.format("Removed %d duplicate instruction block(s)", dedup.removedCount()))
                        .tokensSaved(dedup.tokensSaved())
                        .build());
            }
        }

        // Step 3: Compress verbose context
        if (request.isCompressContext()) {
            CompressionResult compression = compressContext(working);
            working = compression.text();
            if (compression.tokensSaved() > 0) {
                suggestions.add(SuggestionResult.builder()
                        .type("COMPRESSION")
                        .description(String.format("Compressed verbose context blocks, saved ~%d tokens", compression.tokensSaved()))
                        .tokensSaved(compression.tokensSaved())
                        .build());
            }
        }

        int refinedTokens = tokenAnalyzerClient.countTokens(working, "gpt-4o");
        int tokensSaved = originalTokens - refinedTokens;
        double savingsPercent = originalTokens > 0
                ? BigDecimal.valueOf((double) tokensSaved / originalTokens * 100)
                    .setScale(2, RoundingMode.HALF_UP).doubleValue()
                : 0.0;
        int efficiencyScore = calculateEfficiencyScore(original, working, savingsPercent);

        // Persist
        PromptRefinement entity = PromptRefinement.builder()
                .userId(userId)
                .promptId(request.getPromptId())
                .originalText(original)
                .refinedText(working)
                .originalTokens(originalTokens)
                .refinedTokens(refinedTokens)
                .tokensSaved(tokensSaved)
                .savingsPercent(BigDecimal.valueOf(savingsPercent))
                .efficiencyScore(efficiencyScore)
                .createdAt(LocalDateTime.now())
                .build();

        List<RefinementSuggestion> suggestionEntities = suggestions.stream()
                .map(s -> RefinementSuggestion.builder()
                        .refinement(entity)
                        .suggestionType(s.getType())
                        .description(s.getDescription())
                        .tokensSaved(s.getTokensSaved())
                        .applied(true)
                        .build())
                .collect(Collectors.toList());

        entity.setSuggestions(suggestionEntities);
        PromptRefinement saved = refinementRepository.save(entity);

        return RefinementResponse.builder()
                .refinementId(saved.getId())
                .originalText(original)
                .refinedText(working)
                .originalTokens(originalTokens)
                .refinedTokens(refinedTokens)
                .tokensSaved(tokensSaved)
                .savingsPercent(savingsPercent)
                .efficiencyScore(efficiencyScore)
                .suggestions(suggestions)
                .build();
    }

    private FillerResult removeFiller(String text) {
        String lower = text.toLowerCase();
        String result = text;
        int removedCount = 0;
        int savedChars = 0;

        for (String phrase : FILLER_PHRASES) {
            if (lower.contains(phrase)) {
                int len = phrase.length();
                result = result.replaceAll("(?i)" + phrase + "\\s*,?\\s*", "");
                removedCount++;
                savedChars += len;
            }
        }
        int tokensSaved = (int) Math.ceil(savedChars / 4.0);
        return new FillerResult(result.replaceAll("\\s{2,}", " ").trim(), removedCount, tokensSaved);
    }

    private DeduplicationResult deduplicateInstructions(String text) {
        String[] sentences = text.split("[.!?;\\n]+");
        Map<String, String> seen = new LinkedHashMap<>();
        int removedCount = 0;
        int savedChars = 0;

        for (String sentence : sentences) {
            String key = sentence.trim().toLowerCase().replaceAll("\\s+", " ");
            if (!key.isBlank()) {
                if (seen.containsKey(key)) {
                    removedCount++;
                    savedChars += sentence.trim().length();
                } else {
                    seen.put(key, sentence.trim());
                }
            }
        }

        String deduped = String.join(". ", seen.values()).trim();
        int tokensSaved = (int) Math.ceil(savedChars / 4.0);
        return new DeduplicationResult(deduped, removedCount, tokensSaved);
    }

    private CompressionResult compressContext(String text) {
        // Replace verbose multi-word patterns with concise equivalents
        Map<String, String> compressionRules = Map.of(
                "(?i)in the event that ", "if ",
                "(?i)at this point in time ", "now ",
                "(?i)for the reason that ", "because ",
                "(?i)due to the fact that ", "because ",
                "(?i)in spite of the fact that ", "although ",
                "(?i)regardless of the fact that ", "although "
        );

        String result = text;
        int savedChars = 0;
        for (Map.Entry<String, String> rule : compressionRules.entrySet()) {
            String before = result;
            result = result.replaceAll(rule.getKey(), rule.getValue());
            savedChars += before.length() - result.length();
        }

        int tokensSaved = (int) Math.ceil(savedChars / 4.0);
        return new CompressionResult(result, tokensSaved);
    }

    private int calculateEfficiencyScore(String original, String refined, double savingsPct) {
        // Base score starts at 50
        // Savings above 30% adds points; very short prompts score higher
        int score = 50;
        score += (int) Math.min(30, savingsPct * 0.8);
        int avgSentenceLen = refined.length() / Math.max(1, refined.split("[.!?]").length);
        if (avgSentenceLen < 80) score += 10;
        if (avgSentenceLen < 50) score += 10;
        return Math.min(100, score);
    }

    private record FillerResult(String text, int removedCount, int tokensSaved) {}
    private record DeduplicationResult(String text, int removedCount, int tokensSaved) {}
    private record CompressionResult(String text, int tokensSaved) {}
}
