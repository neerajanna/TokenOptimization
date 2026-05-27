package com.tokenplatform.history.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * A user-defined or system-assigned label on a specific {@link PromptHistory} version.
 *
 * Maps to the {@code version_tags} table.
 *
 * Cross-service IDs:
 *   - taggedBy → users.id  (auth-service)
 */
@Entity
@Table(
    name = "version_tags",
    indexes = @Index(name = "idx_version_tags_version", columnList = "version_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VersionTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private PromptHistory promptHistory;

    @Column(name = "tag", nullable = false, length = 100)
    private String tag;

    /** ID of the user who applied this tag (from auth-service). */
    @Column(name = "tagged_by", nullable = false)
    private Long taggedBy;

    @Column(name = "tagged_at", nullable = false, updatable = false)
    private LocalDateTime taggedAt;

    @PrePersist
    protected void onCreate() {
        taggedAt = LocalDateTime.now();
    }
}
