package com.tokenplatform.promptrefinement.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "prompt_refinements")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptRefinement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /**
     * The saved {@link Prompt} this refinement was applied to.
     * NULL when the user refined an ad-hoc (unsaved) text.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prompt_id", insertable = false, updatable = false)
    private Prompt prompt;

    /** Raw FK value — used for queries that don't need the full Prompt loaded. */
    @Column(name = "prompt_id")
    private Long promptId;

    @Column(name = "original_text", nullable = false, columnDefinition = "LONGTEXT")
    private String originalText;

    @Column(name = "refined_text", nullable = false, columnDefinition = "LONGTEXT")
    private String refinedText;

    @Column(name = "original_tokens", nullable = false)
    private Integer originalTokens;

    @Column(name = "refined_tokens", nullable = false)
    private Integer refinedTokens;

    @Column(name = "tokens_saved", nullable = false)
    private Integer tokensSaved;

    @Column(name = "savings_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal savingsPercent;

    @Column(name = "efficiency_score", nullable = false)
    private Integer efficiencyScore;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "refinement", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<RefinementSuggestion> suggestions = new ArrayList<>();
}
