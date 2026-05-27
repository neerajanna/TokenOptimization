package com.tokenplatform.promptrefinement.repository;

import com.tokenplatform.promptrefinement.entity.SavedTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SavedTemplateRepository extends JpaRepository<SavedTemplate, Long> {

    /** All non-archived templates owned by a user, newest first. */
    List<SavedTemplate> findByUserIdAndArchivedFalseOrderByCreatedAtDesc(Long userId);

    /** All non-archived templates visible to a team (TEAM or PUBLIC visibility). */
    @Query("""
            SELECT t FROM SavedTemplate t
            WHERE t.archived = false
              AND (t.teamId = :teamId
                   OR t.visibility = com.tokenplatform.promptrefinement.entity.SavedTemplate.Visibility.PUBLIC)
            ORDER BY t.createdAt DESC
            """)
    List<SavedTemplate> findVisibleToTeam(@Param("teamId") Long teamId);

    /** All non-archived PUBLIC templates. */
    List<SavedTemplate> findByVisibilityAndArchivedFalseOrderByUseCo‌untDesc(
            SavedTemplate.Visibility visibility);

    Optional<SavedTemplate> findByIdAndUserIdAndArchivedFalse(Long id, Long userId);

    Optional<SavedTemplate> findByContentHash(String contentHash);
}
