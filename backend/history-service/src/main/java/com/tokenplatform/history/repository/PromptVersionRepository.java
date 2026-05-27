package com.tokenplatform.history.repository;

import com.tokenplatform.history.entity.PromptVersion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface PromptVersionRepository extends JpaRepository<PromptVersion, Long> {

    List<PromptVersion> findByPromptIdOrderByVersionNumberDesc(Long promptId);

    @Query("SELECT MAX(v.versionNumber) FROM PromptVersion v WHERE v.promptId = :promptId")
    Optional<Integer> findMaxVersionByPromptId(Long promptId);

    /** All versions created by a specific user, newest first (paginated). */
    Page<PromptVersion> findByCreatedByOrderByCreatedAtDesc(Long createdBy, Pageable pageable);
}
