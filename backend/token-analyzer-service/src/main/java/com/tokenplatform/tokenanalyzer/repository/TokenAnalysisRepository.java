package com.tokenplatform.tokenanalyzer.repository;

import com.tokenplatform.tokenanalyzer.entity.TokenAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface TokenAnalysisRepository extends JpaRepository<TokenAnalysis, Long> {
    Optional<TokenAnalysis> findByPromptHash(String promptHash);
    List<TokenAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT SUM(a.promptTokens) FROM TokenAnalysis a WHERE a.userId = :userId")
    Long sumTokensByUserId(Long userId);
}
