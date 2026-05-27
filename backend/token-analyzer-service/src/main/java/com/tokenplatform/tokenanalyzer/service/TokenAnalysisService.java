package com.tokenplatform.tokenanalyzer.service;

import com.tokenplatform.tokenanalyzer.dto.TokenAnalysisDtos.*;
import com.tokenplatform.tokenanalyzer.entity.TokenAnalysis;
import com.tokenplatform.tokenanalyzer.repository.TokenAnalysisRepository;
import com.tokenplatform.tokenanalyzer.repository.TokenizerModelRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenAnalysisService {

    private final TokenAnalysisRepository analysisRepository;
    private final TokenizerModelRepository modelRepository;

    /**
     * Analyzes prompt tokens for all requested models.
     * Results are cached in Redis by prompt hash.
     */
    @Transactional
    @Cacheable(value = "tokenAnalysis", key = "#request.promptHash")
    public AnalysisResponse analyzePrompt(AnalysisRequest request, Long userId) {
        String promptHash = hashPrompt(request.getPromptText());
        log.debug("Analyzing prompt hash={} userId={}", promptHash, userId);

        // Tokenize for each requested model
        List<ModelTokenResult> perModelResults = new ArrayList<>();
        List<String> targetModels = request.getModels() != null && !request.getModels().isEmpty()
                ? request.getModels()
                : List.of("gpt-4o", "gpt-4o-mini", "claude-3-5-sonnet", "claude-3-haiku", "gemini-1-5-flash");

        for (String modelKey : targetModels) {
            int tokenCount = estimateTokenCount(request.getPromptText(), modelKey);
            int contextWindow = modelRepository.findByModelKey(modelKey)
                    .map(m -> m.getContextWindow())
                    .orElse(128000);
            double contextUsedPct = (double) tokenCount / contextWindow * 100;

            perModelResults.add(new ModelTokenResult(modelKey, tokenCount,
                    Math.round(contextUsedPct * 100.0) / 100.0));
        }

        // Duplicate detection
        DuplicateAnalysis dupAnalysis = detectDuplicates(request.getPromptText());

        // Persist analysis
        TokenAnalysis analysis = TokenAnalysis.builder()
                .userId(userId)
                .promptHash(promptHash)
                .originalText(request.getPromptText())
                .promptTokens(perModelResults.stream()
                        .filter(r -> r.getModelKey().equals("gpt-4o"))
                        .mapToInt(ModelTokenResult::getTokenCount).findFirst().orElse(0))
                .duplicateCount(dupAnalysis.duplicateBlockCount())
                .duplicateTokens(dupAnalysis.duplicateTokens())
                .analysisMetadata(buildMetadataJson(perModelResults))
                .createdAt(LocalDateTime.now())
                .build();

        TokenAnalysis saved = analysisRepository.save(analysis);

        return AnalysisResponse.builder()
                .analysisId(saved.getId())
                .promptHash(promptHash)
                .charCount(request.getPromptText().length())
                .wordCount(countWords(request.getPromptText()))
                .perModelResults(perModelResults)
                .duplicateBlockCount(dupAnalysis.duplicateBlockCount())
                .duplicateTokens(dupAnalysis.duplicateTokens())
                .suggestions(buildSuggestions(dupAnalysis))
                .build();
    }

    /**
     * Token count estimation using model-specific approximations.
     * GPT models: ~4 chars per token (cl100k_base approximation)
     * Claude: ~3.5 chars per token
     * Gemini: ~4 chars per token
     */
    public int estimateTokenCount(String text, String modelKey) {
        if (text == null || text.isBlank()) return 0;

        // Split on whitespace and punctuation for a reasonable approximation
        // A production implementation would use the actual tokenizer library
        String[] words = text.trim().split("\\s+");
        int baseWordCount = words.length;

        double charsPerToken = switch (modelKey) {
            case "claude-3-5-sonnet", "claude-3-haiku" -> 3.5;
            case "gemini-1-5-pro", "gemini-1-5-flash"  -> 4.0;
            default -> 4.0; // GPT models
        };

        // Blend word count and character-based estimate
        int charBasedEstimate = (int) Math.ceil(text.length() / charsPerToken);
        // Add overhead for special tokens, role markers etc.
        int overhead = 10;

        return (int) (charBasedEstimate * 0.7 + baseWordCount * 0.3) + overhead;
    }

    private DuplicateAnalysis detectDuplicates(String text) {
        // Split into sentences/instruction blocks
        String[] sentences = text.split("[.!?;\\n]+");
        Map<String, Integer> normalized = new LinkedHashMap<>();

        for (String sentence : sentences) {
            String key = sentence.trim().toLowerCase().replaceAll("\\s+", " ");
            if (!key.isBlank()) {
                normalized.merge(key, 1, Integer::sum);
            }
        }

        int duplicateBlocks = 0;
        int duplicateTokens = 0;
        List<String> duplicateSentences = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : normalized.entrySet()) {
            if (entry.getValue() > 1) {
                duplicateBlocks++;
                duplicateTokens += estimateTokenCount(entry.getKey(), "gpt-4o") * (entry.getValue() - 1);
                duplicateSentences.add(entry.getKey().substring(0, Math.min(80, entry.getKey().length())));
            }
        }

        return new DuplicateAnalysis(duplicateBlocks, duplicateTokens, duplicateSentences);
    }

    private List<String> buildSuggestions(DuplicateAnalysis dup) {
        List<String> suggestions = new ArrayList<>();
        if (dup.duplicateBlockCount() > 0) {
            suggestions.add(String.format(
                "Found %d duplicate instruction block(s). Removing them could save ~%d tokens.",
                dup.duplicateBlockCount(), dup.duplicateTokens()));
        }
        return suggestions;
    }

    private String hashPrompt(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(text.hashCode());
        }
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    private String buildMetadataJson(List<ModelTokenResult> results) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < results.size(); i++) {
            ModelTokenResult r = results.get(i);
            sb.append(String.format("{\"model\":\"%s\",\"tokens\":%d}", r.getModelKey(), r.getTokenCount()));
            if (i < results.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    // Inner helper record
    private record DuplicateAnalysis(int duplicateBlockCount, int duplicateTokens, List<String> duplicateSentences) {}
}
