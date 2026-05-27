package com.tokenplatform.promptrefinement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A user-authored prompt that can be saved, versioned, and refined.
 *
 * Maps to the {@code prompts} table (shared PROMPT domain, owned by this service).
 *
 * Relationships (within prompt-refinement-service):
 *   - OneToMany → PromptRefinement  (cascade ALL, orphan removal)
 *   - OneToMany → SavedTemplate     (a template can originate from a prompt; optional)
 *
 * Cross-service references stored as plain IDs:
 *   - userId  → users.id       (auth-service)
 *   - teamId  → teams.id       (team-service)
 */
@Entity
@Table(
    name = "prompts",
    indexes = {
        @Index(name = "idx_prompts_user",  columnList = "user_id"),
        @Index(name = "idx_prompts_team",  columnList = "team_id"),
        @Index(name = "idx_prompts_hash",  columnList = "content_hash")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prompt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ID of the user who created this prompt (from auth-service). */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /**
     * Optional team this prompt belongs to.
     * NULL means the prompt is personal.
     */
    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "content", nullable = false, columnDefinition = "LONGTEXT")
    private String content;

    /**
     * SHA-256 hash of the normalised content.
     * Used for fast duplicate detection without full-text comparison.
     */
    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    /**
     * When {@code true} this prompt is also catalogued as a reusable template.
     * See {@link SavedTemplate} for the full template representation.
     */
    @Column(name = "is_template", nullable = false)
    @Builder.Default
    private Boolean isTemplate = false;

    /**
     * Arbitrary JSON array of tags, e.g. {@code ["production","v2","summarisation"]}.
     * Stored as-is; deserialise with your JSON library of choice.
     */
    @Column(name = "tags", columnDefinition = "JSON")
    private String tags;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // ── Relationships ──────────────────────────────────────────────────────────

    /**
     * All refinement passes applied to this prompt.
     * Cascade ALL so that deleting a prompt removes its refinement history.
     */
    @OneToMany(mappedBy = "prompt", cascade = CascadeType.ALL,
               orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PromptRefinement> refinements = new ArrayList<>();

    // ── Lifecycle ──────────────────────────────────────────────────────────────

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // ── Convenience helpers ────────────────────────────────────────────────────

    public void addRefinement(PromptRefinement refinement) {
        refinements.add(refinement);
        refinement.setPrompt(this);
    }
}
