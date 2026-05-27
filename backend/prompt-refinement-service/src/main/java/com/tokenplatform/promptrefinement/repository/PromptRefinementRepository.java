package com.tokenplatform.promptrefinement.repository;

import com.tokenplatform.promptrefinement.entity.PromptRefinement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface PromptRefinementRepository extends JpaRepository<PromptRefinement, Long> {

    List<PromptRefinement> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT SUM(r.tokensSaved) FROM PromptRefinement r WHERE r.userId = :userId")
    Long totalTokensSavedByUser(Long userId);
}
