package com.tokenplatform.team.controller;

import com.tokenplatform.team.dto.TeamDtos.*;
import com.tokenplatform.team.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teams")
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;

    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(
            @RequestBody CreateTeamRequest request,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamService.createTeam(request, userId));
    }

    @GetMapping
    public ResponseEntity<List<TeamResponse>> getMyTeams(@RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(teamService.getUserTeams(userId));
    }

    @GetMapping("/{teamId}")
    public ResponseEntity<TeamResponse> getTeam(
            @PathVariable Long teamId,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(teamService.getTeam(teamId, userId));
    }

    @GetMapping("/{teamId}/members")
    public ResponseEntity<List<MemberResponse>> getMembers(
            @PathVariable Long teamId,
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(teamService.getTeamMembers(teamId, userId));
    }

    @PostMapping("/{teamId}/members")
    public ResponseEntity<Void> addMember(
            @PathVariable Long teamId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestBody AddMemberRequest request) {
        teamService.addMember(teamId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/{teamId}/members/{targetUserId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable Long teamId,
            @PathVariable Long targetUserId,
            @RequestHeader("X-User-Id") Long userId) {
        teamService.removeMember(teamId, userId, targetUserId);
        return ResponseEntity.noContent().build();
    }
}
