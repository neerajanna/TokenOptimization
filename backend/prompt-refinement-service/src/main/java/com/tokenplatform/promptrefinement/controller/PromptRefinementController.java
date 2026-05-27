package com.tokenplatform.promptrefinement.controller;

import com.tokenplatform.promptrefinement.dto.RefinementDtos.*;
import com.tokenplatform.promptrefinement.service.PromptRefinementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/prompts")
@RequiredArgsConstructor
public class PromptRefinementController {

    private final PromptRefinementService refinementService;

    @PostMapping("/refine")
    public ResponseEntity<RefinementResponse> refine(
            @Valid @RequestBody RefinementRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(refinementService.refinePrompt(request, userId));
    }

    @GetMapping("/refinements/{refinementId}")
    public ResponseEntity<Object> getRefinement(
            @PathVariable Long refinementId,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok().build();
    }
}
