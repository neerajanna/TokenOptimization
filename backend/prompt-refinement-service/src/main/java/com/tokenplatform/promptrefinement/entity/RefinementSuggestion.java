package com.tokenplatform.promptrefinement.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "refinement_suggestions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "refinement_id", nullable = false)
    private PromptRefinement refinement;

    @Column(name = "suggestion_type", nullable = false, length = 50)
    private String suggestionType;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "original_text", columnDefinition = "TEXT")
    private String originalText;

    @Column(name = "suggested_text", columnDefinition = "TEXT")
    private String suggestedText;

    @Column(name = "tokens_saved", nullable = false)
    @Builder.Default
    private Integer tokensSaved = 0;

    @Column(name = "applied", nullable = false)
    @Builder.Default
    private Boolean applied = false;
}
