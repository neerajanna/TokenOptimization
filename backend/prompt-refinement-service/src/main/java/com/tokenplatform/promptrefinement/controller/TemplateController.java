package com.tokenplatform.promptrefinement.controller;

import com.tokenplatform.promptrefinement.dto.TemplateDtos.*;
import com.tokenplatform.promptrefinement.service.TemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/prompts")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;

    /**
     * POST /api/prompts/save-template
     * Save a reusable prompt template.  Strips filler whitespace from content
     * and measures base token count before persisting.
     *
     * Request:  { name, content, category, visibility,
     *             description?, teamId?, variables[] }
     * Response: 201 Created — full TemplateResponse
     * Errors:   400 Bad Request (validation)
     *           422 Unprocessable Entity (teamId required for TEAM visibility)
     */
    @PostMapping("/save-template")
    public ResponseEntity<TemplateResponse> saveTemplate(
            @Valid @RequestBody SaveTemplateRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        TemplateResponse response = templateService.saveTemplate(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * GET /api/prompts/templates
     * List all non-archived templates owned by the authenticated user.
     * Returns lightweight summaries (id, name, category, visibility, tokenCount, useCount).
     *
     * Response: 200 OK — List<TemplateSummary>
     */
    @GetMapping("/templates")
    public ResponseEntity<List<TemplateSummary>> listTemplates(
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(templateService.listTemplates(userId));
    }

    /**
     * GET /api/prompts/templates/{templateId}
     * Retrieve the full detail of a single template.  Ownership is enforced
     * (only the creator can fetch PRIVATE or TEAM templates here).
     *
     * Response: 200 OK — TemplateResponse
     * Errors:   404 Not Found | 403 Forbidden
     */
    @GetMapping("/templates/{templateId}")
    public ResponseEntity<TemplateResponse> getTemplate(
            @PathVariable Long templateId,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(templateService.getTemplate(templateId, userId));
    }

    /**
     * DELETE /api/prompts/templates/{templateId}
     * Soft-delete (archive) a template owned by the authenticated user.
     *
     * Response: 204 No Content
     * Errors:   404 Not Found
     */
    @DeleteMapping("/templates/{templateId}")
    public ResponseEntity<Void> archiveTemplate(
            @PathVariable Long templateId,
            @RequestHeader("X-User-Id") Long userId) {
        templateService.archiveTemplate(templateId, userId);
        return ResponseEntity.noContent().build();
    }
}
