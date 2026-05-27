package com.tokenplatform.promptrefinement.service;

import com.tokenplatform.promptrefinement.client.TokenAnalyzerClient;
import com.tokenplatform.promptrefinement.dto.TemplateDtos.*;
import com.tokenplatform.promptrefinement.entity.SavedTemplate;
import com.tokenplatform.promptrefinement.entity.TemplateVariable;
import com.tokenplatform.promptrefinement.exception.RefinementException;
import com.tokenplatform.promptrefinement.repository.SavedTemplateRepository;
import com.tokenplatform.promptrefinement.util.TextNormalizationUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateService {

    private final SavedTemplateRepository templateRepository;
    private final TokenAnalyzerClient tokenAnalyzerClient;

    // ── Create ────────────────────────────────────────────────

    @Transactional
    public TemplateResponse saveTemplate(SaveTemplateRequest request, Long userId) {
        validateVisibility(request);

        String normalizedContent = TextNormalizationUtil.normalize(request.getContent());
        String contentHash = sha256(normalizedContent);

        // Count tokens using "gpt-4o" as the base estimate
        int baseTokenCount = tokenAnalyzerClient.countTokens(normalizedContent, "gpt-4o");

        SavedTemplate template = SavedTemplate.builder()
                .userId(userId)
                .teamId(request.getTeamId())
                .name(request.getName().trim())
                .description(request.getDescription())
                .content(normalizedContent)
                .contentHash(contentHash)
                .category(request.getCategory().toUpperCase())
                .visibility(SavedTemplate.Visibility.valueOf(request.getVisibility().name()))
                .baseTokenCount(baseTokenCount)
                .build();

        // Attach variable definitions
        if (request.getVariables() != null) {
            request.getVariables().forEach(v -> {
                TemplateVariable variable = TemplateVariable.builder()
                        .template(template)
                        .key(v.getKey().toUpperCase())
                        .displayName(v.getDisplayName())
                        .description(v.getDescription())
                        .defaultValue(v.getDefaultValue())
                        .required(v.isRequired())
                        .sortOrder(v.getSortOrder())
                        .build();
                template.getVariables().add(variable);
            });
        }

        SavedTemplate saved = templateRepository.save(template);
        log.info("Template saved: id={} userId={} name={}", saved.getId(), userId, saved.getName());
        return toResponse(saved);
    }

    // ── Read ──────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<TemplateSummary> listTemplates(Long userId) {
        return templateRepository
                .findByUserIdAndArchivedFalseOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public TemplateResponse getTemplate(Long templateId, Long userId) {
        return templateRepository
                .findByIdAndUserIdAndArchivedFalse(templateId, userId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Template not found or not accessible: " + templateId));
    }

    // ── Archive (soft-delete) ─────────────────────────────────

    @Transactional
    public void archiveTemplate(Long templateId, Long userId) {
        SavedTemplate template = templateRepository
                .findByIdAndUserIdAndArchivedFalse(templateId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Template not found: " + templateId));
        template.setArchived(true);
        templateRepository.save(template);
        log.info("Template archived: id={} userId={}", templateId, userId);
    }

    // ── Helpers ───────────────────────────────────────────────

    private void validateVisibility(SaveTemplateRequest request) {
        if (request.getVisibility() == Visibility.TEAM && request.getTeamId() == null) {
            throw new RefinementException("teamId is required when visibility is TEAM");
        }
    }

    private TemplateResponse toResponse(SavedTemplate t) {
        List<TemplateVariableResponse> vars = t.getVariables() == null
                ? Collections.emptyList()
                : t.getVariables().stream()
                        .map(v -> new TemplateVariableResponse(
                                v.getId(), v.getKey(), v.getDisplayName(),
                                v.getDescription(), v.getDefaultValue(),
                                v.getRequired(), v.getSortOrder()))
                        .toList();

        return TemplateResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .description(t.getDescription())
                .content(t.getContent())
                .category(t.getCategory())
                .visibility(Visibility.valueOf(t.getVisibility().name()))
                .teamId(t.getTeamId())
                .userId(t.getUserId())
                .baseTokenCount(t.getBaseTokenCount())
                .useCount(t.getUseCount())
                .avgTokenCount(t.getAvgTokenCount())
                .archived(t.getArchived())
                .variables(vars)
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }

    private TemplateSummary toSummary(SavedTemplate t) {
        return TemplateSummary.builder()
                .id(t.getId())
                .name(t.getName())
                .category(t.getCategory())
                .visibility(Visibility.valueOf(t.getVisibility().name()))
                .baseTokenCount(t.getBaseTokenCount())
                .useCount(t.getUseCount())
                .createdAt(t.getCreatedAt())
                .build();
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
