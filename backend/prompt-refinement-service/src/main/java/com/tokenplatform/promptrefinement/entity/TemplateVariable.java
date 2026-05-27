package com.tokenplatform.promptrefinement.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "template_variables",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_template_variable",
                columnNames = {"template_id", "variable_key"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TemplateVariable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private SavedTemplate template;

    @Column(name = "variable_key", nullable = false, length = 100)
    private String key;

    @Column(name = "display_name", nullable = false, length = 200)
    private String displayName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "default_value", columnDefinition = "TEXT")
    private String defaultValue;

    @Column(name = "is_required", nullable = false)
    @Builder.Default
    private Boolean required = true;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
