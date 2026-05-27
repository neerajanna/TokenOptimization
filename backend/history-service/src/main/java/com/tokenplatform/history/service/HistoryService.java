package com.tokenplatform.history.service;

import com.tokenplatform.history.dto.HistoryDtos.*;
import com.tokenplatform.history.entity.PromptVersion;
import com.tokenplatform.history.repository.PromptVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HistoryService {

    private final PromptVersionRepository versionRepository;

    @Transactional
    public VersionResponse saveVersion(SaveVersionRequest request, Long userId) {
        int nextVersionNum = versionRepository
                .findMaxVersionByPromptId(request.getPromptId())
                .map(v -> v + 1)
                .orElse(1);

        PromptVersion version = PromptVersion.builder()
                .promptId(request.getPromptId())
                .versionNumber(nextVersionNum)
                .content(request.getContent())
                .contentHash(hashContent(request.getContent()))
                .tokenCount(request.getTokenCount())
                .label(request.getLabel())
                .changeSummary(request.getChangeSummary())
                .createdBy(userId)
                .source(request.getSource() != null ? request.getSource() : "MANUAL")
                .createdAt(LocalDateTime.now())
                .build();

        PromptVersion saved = versionRepository.save(version);
        log.info("Saved version v{} for promptId={} by userId={}", nextVersionNum, request.getPromptId(), userId);
        return toVersionResponse(saved);
    }

    public List<VersionResponse> getVersionHistory(Long promptId, Long userId) {
        return versionRepository.findByPromptIdOrderByVersionNumberDesc(promptId)
                .stream()
                .map(this::toVersionResponse)
                .collect(Collectors.toList());
    }

    public DiffResponse computeDiff(Long versionId1, Long versionId2) {
        PromptVersion v1 = versionRepository.findById(versionId1)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version " + versionId1 + " not found"));
        PromptVersion v2 = versionRepository.findById(versionId2)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version " + versionId2 + " not found"));

        List<DiffLine> diff = computeTextDiff(v1.getContent(), v2.getContent());
        int tokenDelta = (v2.getTokenCount() != null && v1.getTokenCount() != null)
                ? v2.getTokenCount() - v1.getTokenCount() : 0;

        return DiffResponse.builder()
                .versionId1(versionId1)
                .versionNumber1(v1.getVersionNumber())
                .versionId2(versionId2)
                .versionNumber2(v2.getVersionNumber())
                .diff(diff)
                .tokenDelta(tokenDelta)
                .build();
    }

    @Transactional
    public VersionResponse restoreVersion(Long promptId, Long versionId, Long userId) {
        PromptVersion source = versionRepository.findById(versionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version not found"));

        SaveVersionRequest restoreRequest = new SaveVersionRequest();
        restoreRequest.setPromptId(promptId);
        restoreRequest.setContent(source.getContent());
        restoreRequest.setTokenCount(source.getTokenCount());
        restoreRequest.setChangeSummary("Restored from v" + source.getVersionNumber());
        restoreRequest.setSource("RESTORE");

        return saveVersion(restoreRequest, userId);
    }

    private List<DiffLine> computeTextDiff(String text1, String text2) {
        String[] lines1 = text1.split("\\n");
        String[] lines2 = text2.split("\\n");
        List<DiffLine> result = new ArrayList<>();

        // Simple line-level diff (Myers algorithm would be used in production)
        java.util.Set<String> set1 = new java.util.HashSet<>(java.util.Arrays.asList(lines1));
        java.util.Set<String> set2 = new java.util.HashSet<>(java.util.Arrays.asList(lines2));

        for (String line : lines1) {
            if (!set2.contains(line)) {
                result.add(new DiffLine("REMOVED", line));
            } else {
                result.add(new DiffLine("UNCHANGED", line));
            }
        }
        for (String line : lines2) {
            if (!set1.contains(line)) {
                result.add(new DiffLine("ADDED", line));
            }
        }
        return result;
    }

    private String hashContent(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(content.hashCode());
        }
    }

    private VersionResponse toVersionResponse(PromptVersion v) {
        return VersionResponse.builder()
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
                .build();
    }
}
