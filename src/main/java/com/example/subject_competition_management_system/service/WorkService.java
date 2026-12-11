package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.work.WorkGradeRequest;
import com.example.subject_competition_management_system.dto.work.WorkResponse;
import com.example.subject_competition_management_system.dto.work.WorkSubmitRequest;
import com.example.subject_competition_management_system.dto.work.WorkVersionResponse;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.Work;
import com.example.subject_competition_management_system.entity.WorkVersion;
import com.example.subject_competition_management_system.entity.Review;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.example.subject_competition_management_system.repository.WorkVersionRepository;
import com.example.subject_competition_management_system.repository.ReviewRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.security.SecurityUtils;
import com.example.subject_competition_management_system.utils.MathUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class WorkService {

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private WorkVersionRepository workVersionRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ChatService chatService;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private TeamService teamService;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private UserRepository userRepository;

    @Transactional
    public WorkResponse submitWork(WorkSubmitRequest request, String userId) {
        Long teamId = request.getTeamId();
        if (teamId == null) {
            throw new RuntimeException("队伍ID不能为空");
        }
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        // 检查队伍状态是否允许提交作品
        teamService.checkTeamActionAllowed(team, false);

        if (!team.getCaptain().getUid().equals(userId)) {
            throw new RuntimeException("只有队长可以提交作品");
        }
        
        if (team.getCompetition().getCompStartTime() != null && LocalDateTime.now().isBefore(team.getCompetition().getCompStartTime())) {
            throw new RuntimeException("比赛尚未开始");
        }
        
        // If work exists, we update it and create a new version
        Optional<Work> existingWork = workRepository.findByTeamId(team.getId());
        Work work;
        int nextVersionNumber = 1;
        
        if (existingWork.isPresent()) {
            work = existingWork.get();
            // Check if competition is in a valid state for submission
            String status = team.getCompetition().getStatus();
            if (!"ONGOING".equals(status) && !"REGISTRATION".equals(status) && !"PREPARING".equals(status)) {
                throw new RuntimeException("当前阶段不允许提交或更新作品");
            }
            
            // Get current max version number
            List<WorkVersion> versions = workVersionRepository.findByWorkIdOrderByVersionNumberDesc(work.getId());
            if (!versions.isEmpty()) {
                nextVersionNumber = versions.get(0).getVersionNumber() + 1;
            }
            
            work.setFileUrl(request.getFileUrl());
            work.setTitle(request.getTitle());
            work.setDescription(request.getDescription());
        } else {
            // Validate competition status for first-time submission
            String status = team.getCompetition().getStatus();
            if (!"ONGOING".equals(status) && !"REGISTRATION".equals(status) && !"PREPARING".equals(status)) {
                throw new RuntimeException("当前阶段不允许提交作品");
            }
            
            work = new Work();
            work.setTeam(team);
            work.setTitle(request.getTitle());
            work.setDescription(request.getDescription());
            work.setFileUrl(request.getFileUrl());
            work.setStatus("SUBMITTED");
        }
        
        work = workRepository.save(work);
        
        // Create WorkVersion record
        WorkVersion version = new WorkVersion();
        version.setWork(work);
        version.setFileUrl(request.getFileUrl());
        version.setVersionNumber(nextVersionNumber);
        version.setIsFinal(true); // Latest submission is final by default
        
        // Set all other versions as not final
        List<WorkVersion> otherVersions = workVersionRepository.findByWorkIdOrderByVersionNumberDesc(work.getId());
        for (WorkVersion v : otherVersions) {
            v.setIsFinal(false);
            workVersionRepository.save(v);
        }
        
        workVersionRepository.save(version);
        
        // 赋予团队成员技能经验值 (XP)
        if (team.getCompetition().getExpertTags() != null) {
            List<TeamMember> members = teamMemberRepository.findByTeamId(team.getId());
            List<String> tagNames = team.getCompetition().getExpertTags().stream()
                    .map(com.example.subject_competition_management_system.entity.ExpertTag::getName)
                    .collect(Collectors.toList());
            for (TeamMember member : members) {
                recommendationService.grantSkillXP(member.getUser().getUid(), tagNames, 10);
            }
        }
        
        // 系统助手发送群聊消息
        final Work savedWork = work;
        chatGroupRepository.findByTeamId(team.getId()).ifPresent(group -> {
            String content = "📤 作品动态：队伍已成功提交/更新作品《" + savedWork.getTitle() + "》(版本 v" + version.getVersionNumber() + ")。";
            chatService.sendSystemMessage(group.getId(), content);
        });
        
        return mapToWorkResponse(work);
    }

    @Transactional
    public WorkResponse setFinalVersion(Long workId, Long versionId, String userId) {
        Work work = workRepository.findById(Objects.requireNonNull(workId))
                .orElseThrow(() -> new RuntimeException("作品不存在"));
        
        if (!work.getTeam().getCaptain().getUid().equals(userId)) {
            throw new RuntimeException("只有队长可以设置最终版本");
        }
        
        List<WorkVersion> versions = workVersionRepository.findByWorkIdOrderByVersionNumberDesc(workId);
        WorkVersion finalVersion = null;
        for (WorkVersion v : versions) {
            if (v.getId().equals(versionId)) {
                v.setIsFinal(true);
                finalVersion = v;
            } else {
                v.setIsFinal(false);
            }
            workVersionRepository.save(v);
        }
        
        if (finalVersion == null) {
            throw new RuntimeException("版本不存在");
        }
        
        // Sync main work fileUrl with the final version
        work.setFileUrl(finalVersion.getFileUrl());
        workRepository.save(work);
        
        return mapToWorkResponse(work);
    }

    @Transactional
    public WorkResponse rollbackVersion(Long workId, Long versionId, String userId) {
        return setFinalVersion(workId, versionId, userId); // Same logic: setting a version as final acts as a rollback
    }

    @Transactional(readOnly = true)
    public List<WorkResponse> getWorksByCompetition(Long competitionId) {
        List<Work> works = workRepository.findByTeamCompetitionId(competitionId);
        if (works == null) {
            return java.util.Collections.emptyList();
        }
        return works.stream()
                .filter(java.util.Objects::nonNull)
                .map(this::mapToWorkResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public WorkResponse getWorkById(Long workId) {
        Work work = workRepository.findById(Objects.requireNonNull(workId))
                .orElseThrow(() -> new RuntimeException("作品不存在"));
        return mapToWorkResponse(work);
    }

    @Transactional(readOnly = true)
    public List<WorkResponse> getAllWorks() {
        List<Work> works;
        if (SecurityUtils.isDeptAdmin()) {
            Long deptId = SecurityUtils.getCurrentUserDepartmentId();
            works = workRepository.findByTeamCompetitionDepartmentId(deptId);
        } else {
            works = workRepository.findAll();
        }
        return works.stream()
                .map(this::mapToWorkResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public WorkResponse gradeWork(Long workId, WorkGradeRequest request, String reviewerId) {
        if (workId == null) {
            throw new RuntimeException("作品ID不能为空");
        }
        Work work = workRepository.findById(workId)
                .orElseThrow(() -> new RuntimeException("作品不存在"));

        User reviewer = userRepository.findByUid(reviewerId)
                .orElseThrow(() -> new RuntimeException("评审用户不存在"));

        Review review = reviewRepository.findByWorkIdAndJudgeUid(workId, reviewerId).orElse(null);
        if (review == null) {
            review = new Review();
            review.setWork(work);
            review.setJudge(reviewer);
            review.setRound(1);
        }
        review.setScore(MathUtils.roundToOneDecimal(request.getScore()));
        review.setComment(request.getFeedback());
        review = reviewRepository.save(review);

        work.setStatus("GRADED");
        work.setScore(review.getScore());
        work.setFeedback(request.getFeedback());
        work = workRepository.save(work);

        // Notify team captain
        notificationService.sendNotification(
                work.getTeam().getCaptain().getUid(),
                "REVIEW",
                "作品评分",
                "您的作品 '" + work.getTitle() + "' 已评分。得分: " + MathUtils.roundToOneDecimal(work.getScore())
        );

        return mapToWorkResponse(work);
    }
    
    public WorkResponse mapToWorkResponse(Work work) {
        if (work == null) return null;
        WorkResponse response = new WorkResponse();
        response.setId(work.getId());
        
        try {
            if (work.getTeam() != null) {
                response.setTeamId(work.getTeam().getId());
                response.setTeamName(work.getTeam().getName());
            }
        } catch (Exception e) {
            // Handle potential LazyInitializationException
        }
        
        try {
            if (work.getTeam() != null && work.getTeam().getCompetition() != null) {
                response.setCompetitionId(work.getTeam().getCompetition().getId());
                response.setCompetitionTitle(work.getTeam().getCompetition().getTitle());
            }
        } catch (Exception e) {
            // Handle potential LazyInitializationException
        }
        response.setTitle(work.getTitle());
        response.setDescription(work.getDescription());
        response.setFileUrl(work.getFileUrl());
        response.setStatus(work.getStatus());
        response.setScore(work.getScore());
        response.setFeedback(work.getFeedback());

        // Check if reviewed by current user
        response.setIsReviewedByMe(false);
        try {
            String currentUserId = SecurityUtils.getCurrentUserId();
            if (currentUserId != null) {
                response.setIsReviewedByMe(reviewRepository.existsByWorkIdAndJudgeUid(work.getId(), currentUserId));
            }
        } catch (Exception e) {
            // Context might not be available
        }
        
        // Add version history
        List<WorkVersion> versions = workVersionRepository.findByWorkIdOrderByVersionNumberDesc(work.getId());
        response.setVersions(versions.stream().map(v -> {
            WorkVersionResponse vr = new WorkVersionResponse();
            vr.setId(v.getId());
            vr.setFileUrl(v.getFileUrl());
            vr.setVersionNumber(v.getVersionNumber());
            vr.setSubmitTime(v.getSubmitTime());
            vr.setIsFinal(v.getIsFinal());
            vr.setRemark(v.getRemark());
            return vr;
        }).collect(Collectors.toList()));
        
        return response;
    }
}
