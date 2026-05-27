package com.tokenplatform.team.repository;

import com.tokenplatform.team.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface TeamRepository extends JpaRepository<Team, Long> {
    boolean existsBySlug(String slug);

    @Query("SELECT t FROM Team t JOIN TeamMember m ON m.teamId = t.id WHERE m.userId = :userId AND t.isActive = true")
    List<Team> findTeamsByUserId(Long userId);
}
