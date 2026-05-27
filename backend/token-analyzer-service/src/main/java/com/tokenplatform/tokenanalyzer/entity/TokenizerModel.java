package com.tokenplatform.tokenanalyzer.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "tokenizer_models")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TokenizerModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "model_key", nullable = false, unique = true, length = 100)
    private String modelKey;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "tokenizer_type", nullable = false)
    private String tokenizerType;

    @Column(name = "context_window", nullable = false)
    private Integer contextWindow;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;
}
