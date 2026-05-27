package com.tokenplatform.team.service;

import com.tokenplatform.team.dto.TeamDtos.*;
import com.tokenplatform.team.entity.Team;
import com.tokenplatform.team.entity.TeamMember;
import com.tokenplatform.team.repository.TeamMemberRepository;
import com.tokenplatform.team.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository memberRepository;

    @Transactional
    public TeamResponse createTeam(CreateTeamRequest request, Long ownerUserId) {
        String slug = generateSlug(request.getName());
        if (teamRepository.existsBySlug(slug)) {
            slug = slug + "-" + System.currentTimeMillis();
        }

        Team team = Team.builder()
                .name(request.getName())
                .slug(slug)
                .description(request.getDescription())
                .ownerId(ownerUserId)
                .monthlyBudget(request.getMonthlyBudget())
                .tokenQuota(request.getTokenQuota())
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        Team saved = teamRepository.save(team);

        // Auto-add owner as OWNER member
        TeamMember ownerMember = TeamMember.builder()
                .teamId(saved.getId())
                .userId(ownerUserId)
                .role("OWNER")
                .joinedAt(LocalDateTime.now())
                .build();
        memberRepository.save(ownerMember);

        log.info("Team created: teamId={} name='{}' by userId={}", saved.getId(), saved.getName(), ownerUserId);
        return toTeamResponse(saved);
    }

    public List<TeamResponse> getUserTeams(Long userId) {
        return teamRepository.findTeamsByUserId(userId)
                .stream()
                .map(this::toTeamResponse)
                .collect(Collectors.toList());
    }

    public TeamResponse getTeam(Long teamId, Long userId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        validateMembership(teamId, userId);
        return toTeamResponse(team);
    }

    @Transactional
    public void addMember(Long teamId, Long requesterId, AddMemberRequest request) {
        validateOwnerOrEditor(teamId, requesterId);

        if (memberRepository.existsByTeamIdAndUserId(teamId, request.getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a member of this team");
        }

        TeamMember member = TeamMember.builder()
                .teamId(teamId)
                .userId(request.getUserId())
                .role(request.getRole() != null ? request.getRole() : "VIEWER")
                .joinedAt(LocalDateTime.now())
                .build();
        memberRepository.save(member);
        log.info("User {} added to team {} with role {}", request.getUserId(), teamId, member.getRole());
    }

    @Transactional
    public void removeMember(Long teamId, Long requesterId, Long targetUserId) {
        validateOwnerOrEditor(teamId, requesterId);

        TeamMember member = memberRepository.findByTeamIdAndUserId(teamId, targetUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found"));

        if ("OWNER".equals(member.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot remove team owner");
        }
        memberRepository.delete(member);
    }

    public List<MemberResponse> getTeamMembers(Long teamId, Long userId) {
        validateMembership(teamId, userId);
        return memberRepository.findByTeamId(teamId)
                .stream()
                .map(m -> new MemberResponse(m.getId(), m.getTeamId(), m.getUserId(), m.getRole(), m.getJoinedAt()))
                .collect(Collectors.toList());
    }

    private void validateMembership(Long teamId, Long userId) {
        if (!memberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this team");
        }
    }

    private void validateOwnerOrEditor(Long teamId, Long userId) {
        TeamMember member = memberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this team"));
        if ("VIEWER".equals(member.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Insufficient team permissions");
        }
    }

    private String generateSlug(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("[^\\p{ASCII}]", "");
        return normalized.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s-]", "")
                .trim()
                .replaceAll("\\s+", "-");
    }

    private TeamResponse toTeamResponse(Team team) {
        return TeamResponse.builder()
                .id(team.getId())
                .name(team.getName())
                .slug(team.getSlug())
                .description(team.getDescription())
                .ownerId(team.getOwnerId())
                .monthlyBudget(team.getMonthlyBudget())
                .tokenQuota(team.getTokenQuota())
                .createdAt(team.getCreatedAt())
                .build();
    }
}
