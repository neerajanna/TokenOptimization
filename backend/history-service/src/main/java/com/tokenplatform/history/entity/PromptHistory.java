package com.tokenplatform.history.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A versioned snapshot of a prompt's content.
 *
 * Maps to the {@code prompt_versions} table.  Every time a prompt's content
 * changes — through manual edit, a refinement pass, or a restore — a new
 * PromptHistory row is inserted.  Rows are immutable after creation.
 *
 * Relationships (within history-service):
 *   - OneToMany → VersionTag  (cascade ALL, orphan removal)
 *
 * Cross-service IDs (stored as raw Longs — no cross-service JPA joins):
 *   - promptId   → prompts.id   (prompt-refinement-service)
 *   - createdBy  → users.id     (auth-service)
 */
@Entity
@Table(
    name = "prompt_versions",
    uniqueConstraints = @UniqueConstraint(
        name  = "uq_prompt_version",
        columnNames = {"prompt_id", "version_number"}
    ),
    indexes = {
        @Index(name = "idx_versions_prompt",  columnList = "prompt_id"),
        @Index(name = "idx_versions_created", columnList = "created_at")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * The logical prompt this version belongs to.
     * Stored as a raw ID because prompts live in a different microservice.
     */
    @Column(name = "prompt_id", nullable = false)
    private Long promptId;

    /**
     * Monotonically increasing version counter per prompt.
     * The combination (promptId, versionNumber) is unique.
     */
    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    /** Full text of the prompt at this version. */
    @Column(name = "content", nullable = false, columnDefinition = "LONGTEXT")
    private String content;

    /**
     * SHA-256 hex hash of {@link #content}.
     * Used to quickly detect whether two versions are identical.
     */
    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    /**
     * Token count estimate at time of save.
     * NULL when the caller did not supply a count.
     */
    @Column(name = "token_count")
    private Integer tokenCount;

    /**
     * Human-readable label, e.g. {@code "production"} or {@code "v2-optimized"}.
     * Optional; used for display and filtering.
     */
    @Column(name = "label", length = 100)
    private String label;

    /**
     * Short description of what changed in this version.
     * E.g. {@code "Removed 3 duplicate sentences, compressed context"}.
     */
    @Column(name = "change_summary", length = 500)
    private String changeSummary;

    /** ID of the user who created this version (from auth-service). */
    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    /**
     * How this version was created.
     * <ul>
     *   <li>{@code MANUAL}    — user edited the prompt directly</li>
     *   <li>{@code REFINEMENT} — created by the prompt-refinement-service</li>
     *   <li>{@code RESTORE}   — user restored an older version</li>
     * </ul>
     */
    @Column(name = "source", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Source source = Source.MANUAL;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // ── Relationships ──────────────────────────────────────────────────────────

    /**
     * Named labels attached to this version by users or automated pipelines.
     * E.g. {@code "stable"}, {@code "reviewed"}, {@code "deployed"}.
     */
    @OneToMany(mappedBy = "promptHistory", cascade = CascadeType.ALL,
               orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<VersionTag> tags = new ArrayList<>();

    // ── Lifecycle ──────────────────────────────────────────────────────────────

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // ── Convenience helpers ────────────────────────────────────────────────────

    public void addTag(VersionTag tag) {
        tags.add(tag);
        tag.setPromptHistory(this);
    }

    // ── Nested enum ───────────────────────────────────────────────────────────

    public enum Source { MANUAL, REFINEMENT, RESTORE }
}
