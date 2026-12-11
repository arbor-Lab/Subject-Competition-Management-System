package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.competition.CompetitionRequest;
import com.example.subject_competition_management_system.dto.team.TeamBatchStatusRequest;
import com.example.subject_competition_management_system.dto.team.TeamResponse;

import com.example.subject_competition_management_system.dto.work.WorkResponse;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.*;
import com.example.subject_competition_management_system.security.SecurityUtils;
import com.example.subject_competition_management_system.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN') or hasRole('DEPT_ADMIN')")
public class AdminController {

    @Autowired
    private CompetitionRepository competitionRepository;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private CompetitionService competitionService;
    @Autowired
    private TeamService teamService;
    @Autowired
    private WorkService workService;

    // --- User Management ---
    // Moved to AdminUserController

    // --- Competition Management ---
    // Create/Read are already in CompetitionController, adding Update/Delete
    @PutMapping("/competitions/{id}")
    public ResponseEntity<?> updateCompetition(@PathVariable Long id, @RequestBody CompetitionRequest request) {
        competitionService.updateCompetition(Objects.requireNonNull(id), request);
        return ResponseEntity.ok("竞赛已更新");
    }

    @DeleteMapping("/competitions/{id}")
    public ResponseEntity<?> deleteCompetition(@PathVariable Long id) {
        if (SecurityUtils.isDeptAdmin()) {
            Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                    .orElseThrow(() -> new RuntimeException("竞赛不存在"));
            Long deptId = SecurityUtils.getCurrentUserDepartmentId();
            if (competition.getDepartment() == null || !competition.getDepartment().getId().equals(deptId)) {
                throw new RuntimeException("无权删除非本学院的竞赛");
            }
        }
        competitionRepository.deleteById(Objects.requireNonNull(id));
        return ResponseEntity.ok("竞赛已删除");
    }

    // --- Team Management ---
    @GetMapping("/teams")
    public ResponseEntity<List<TeamResponse>> getAllTeams() {
        return ResponseEntity.ok(teamService.getAllTeams(true));
    }

    @PutMapping("/teams/{id}/status")
    public ResponseEntity<?> updateTeamStatus(@PathVariable Long id, @RequestParam String status) {
        Team team = teamRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        if (SecurityUtils.isDeptAdmin()) {
            Long deptId = SecurityUtils.getCurrentUserDepartmentId();
            if (team.getCompetition().getDepartment() == null
                    || !team.getCompetition().getDepartment().getId().equals(deptId)) {
                throw new RuntimeException("无权操作非本学院竞赛的队伍");
            }
        }

        team.setStatus(status);
        teamRepository.save(team);
        return ResponseEntity.ok("队伍状态已更新");
    }

    @PostMapping("/teams/batch-status")
    public ResponseEntity<?> batchUpdateTeamStatus(@RequestBody TeamBatchStatusRequest request) {
        List<Team> teams = teamRepository.findAllById(Objects.requireNonNull(request.getIds()));
        for (Team team : teams) {
            if (SecurityUtils.isDeptAdmin()) {
                Long deptId = SecurityUtils.getCurrentUserDepartmentId();
                if (team.getCompetition().getDepartment() == null
                        || !team.getCompetition().getDepartment().getId().equals(deptId)) {
                    continue; // Skip teams from other departments
                }
            }
            team.setStatus(request.getStatus());
        }
        teamRepository.saveAll(teams);
        return ResponseEntity.ok("批量操作成功");
    }

    // --- Work Management ---
    @GetMapping("/works")
    public ResponseEntity<List<WorkResponse>> getAllWorks() {
        return ResponseEntity.ok(workService.getAllWorks());
    }
}
