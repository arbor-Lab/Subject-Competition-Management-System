package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.team.*;
import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.*;
import org.springframework.lang.NonNull;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.security.SecurityUtils;
import com.example.subject_competition_management_system.utils.UserNameUtils;

@Service
public class TeamService {

    @Autowired
    private TeamRepository teamRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private com.example.subject_competition_management_system.repository.ChatGroupMemberRepository chatGroupMemberRepository;

    @Autowired
    private ChatService chatService;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private TeamRecruitmentRepository teamRecruitmentRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private TeamApplicationRepository teamApplicationRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    @org.springframework.context.annotation.Lazy
    private TeamRecruitmentService teamRecruitmentService;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public TeamResponse createTeam(TeamCreateRequest request, String captainId) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(request.getCompetitionId()))
                .orElseThrow(() -> new RuntimeException("竞赛不存在"));

        if (Competition.STATUS_ENDED.equals(competition.getStatus()) ||
                Competition.STATUS_CANCELLED.equals(competition.getStatus())) {
            throw new RuntimeException("竞赛报名已截止");
        }

        User captain = userRepository.findByUid(captainId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 检查用户是否已参加该竞赛的其他队伍（排除指导老师角色）
        List<TeamMember> userTeams = teamMemberRepository.findByUserUid(captainId);
        if (userTeams.stream().anyMatch(tm -> tm.getTeam().getCompetition().getId().equals(competition.getId()) &&
                !"ADVISOR".equals(tm.getRole()))) {
            throw new RuntimeException("您已加入该竞赛的其他队伍");
        }

        Team team = new Team();
        team.setName(request.getName());
        team.setSlogan(request.getSlogan());
        team.setCompetition(competition);
        team.setCaptain(captain);

        LocalDateTime now = LocalDateTime.now();
        if (competition.getRegEndTime() != null && now.isAfter(competition.getRegEndTime())) {
            throw new RuntimeException("报名已结束");
        }

        // Even if registration started, we start as GATHERING so they can add members
        // before submitting
        team.setStatus(Team.STATUS_GATHERING);

        team.setIsRecruiting(false);

        team = teamRepository.save(team);

        // 同步招募状态
        teamRecruitmentService.syncTeamIsRecruitingStatus(team);

        // 将队长添加为成员
        TeamMember member = new TeamMember();
        member.setTeam(team);
        member.setUser(captain);
        member.setRole("CAPTAIN");
        teamMemberRepository.save(member);
        team.getMembers().add(member);

        return mapToTeamResponse(team);
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getTeamsByCompetition(Long competitionId, boolean includeEnded) {
        List<Team> teams = teamRepository.findByCompetitionId(Objects.requireNonNull(competitionId));
        if (teams == null) {
            teams = java.util.Collections.emptyList();
        }

        List<Work> works = workRepository.findByTeamCompetitionId(Objects.requireNonNull(competitionId));
        if (works == null) {
            works = java.util.Collections.emptyList();
        }

        Map<Long, Double> teamScores = works.stream()
                .filter(w -> w != null && w.getTeam() != null && w.getScore() != null)
                .collect(Collectors.toMap(
                        w -> Objects.requireNonNull(w.getTeam().getId()),
                        Work::getScore,
                        (v1, v2) -> v1 > v2 ? v1 : v2));

        return teams.stream()
                .filter(Objects::nonNull)
                .map(this::mapToTeamResponse)
                .filter(t -> t != null && (
                        includeEnded || 
                        t.getAward() != null || 
                        t.getScore() != null ||
                        (!Team.STATUS_ENDED.equals(t.getStatus()) &&
                                !Team.STATUS_DISBANDED.equals(t.getStatus()) &&
                                !Team.STATUS_NOT_REGISTERED.equals(t.getStatus())) ||
                        Team.STATUS_GATHERING.equals(t.getStatus()) ||
                        Team.STATUS_REGISTERED.equals(t.getStatus()) ||
                        Team.STATUS_COMPETING.equals(t.getStatus())
                ))
                .peek(response -> {
                    if (response != null && teamScores.containsKey(response.getId())) {
                        response.setScore(teamScores.get(response.getId()));
                    }
                })
                .sorted((r1, r2) -> {
                    Double s1 = r1.getScore();
                    Double s2 = r2.getScore();
                    if (s1 == null && s2 == null)
                        return 0;
                    if (s1 == null)
                        return 1;
                    if (s2 == null)
                        return -1;
                    return s2.compareTo(s1);
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getMyTeams(String userId, boolean includeEnded) {
        // 应查找用户作为成员的所有队伍，而不仅仅是队长
        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        return memberships.stream()
                .map(TeamMember::getTeam)
                .map(this::mapToTeamResponse)
                .filter(t -> includeEnded ||
                        (!Team.STATUS_ENDED.equals(t.getStatus()) &&
                                !Team.STATUS_DISBANDED.equals(t.getStatus()) &&
                                !Team.STATUS_NOT_REGISTERED.equals(t.getStatus())) ||
                        Team.STATUS_GATHERING.equals(t.getStatus()) ||
                        Team.STATUS_REGISTERED.equals(t.getStatus()) ||
                        Team.STATUS_COMPETING.equals(t.getStatus()))
                .collect(Collectors.toList());
    }

    @Transactional
    public void applyToTeam(Long teamId, String userId, String message) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        if (!Boolean.TRUE.equals(team.getIsRecruiting())) {
            throw new RuntimeException("队伍未开启招募");
        }

        // 检查竞赛报名是否已结束
        Competition comp = team.getCompetition();
        if (comp.getRegEndTime() != null && LocalDateTime.now().isAfter(comp.getRegEndTime())) {
            throw new RuntimeException("该竞赛报名已截止，无法加入队伍");
        }

        User user = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(teamId), userId).isPresent()) {
            throw new RuntimeException("已加入该队伍");
        }

        // 检查是否已有待处理申请
        List<TeamApplication> pendingApps = teamApplicationRepository.findByUserUid(userId);
        if (pendingApps.stream().anyMatch(a -> a.getTeam().getId().equals(teamId) && "PENDING".equals(a.getStatus()))) {
            throw new RuntimeException("您已有待处理的申请");
        }

        // 检查用户是否已参加该竞赛的其他队伍（排除指导老师角色）
        List<TeamMember> userMemberships = teamMemberRepository.findByUserUid(userId);
        if (userMemberships.stream()
                .anyMatch(tm -> tm.getTeam().getCompetition().getId().equals(team.getCompetition().getId()) &&
                        !"ADVISOR".equals(tm.getRole()))) {
            throw new RuntimeException("您已加入该竞赛的其他队伍");
        }

        TeamApplication application = new TeamApplication();
        application.setTeam(team);
        application.setUser(user);
        application.setMessage(message);
        application.setStatus("PENDING");
        teamApplicationRepository.save(application);

        // 通知队长
        notificationService.sendNotification(
                team.getCaptain().getUid(),
                "TEAM_APPLICATION",
                "入队申请",
                "用户 " + UserNameUtils.resolveDisplayName(user) + " 申请加入 " + team.getName(),
                teamId // 用于跳转的目标ID
        );
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void handleApplication(Long applicationId, String captainId, boolean accept) {
        TeamApplication app = teamApplicationRepository.findById(Objects.requireNonNull(applicationId))
                .orElseThrow(() -> new RuntimeException("申请不存在"));

        Team team = app.getTeam();
        // 检查队伍状态是否允许管理
        checkTeamActionAllowed(team, false); // handleApplication caller is always a user (captain), admins use AdminController which usually doesn't call this directly or we can pass isAdmin if needed.

        if (!team.getCaptain().getUid().equals(captainId)) {
            throw new RuntimeException("无权操作");
        }

        if (accept) {
            // 检查该用户是否在申请后已经加入了该竞赛的其他队伍
            List<TeamMember> userMemberships = teamMemberRepository.findByUserUid(app.getUser().getUid());
            if (userMemberships.stream()
                    .anyMatch(tm -> tm.getTeam().getCompetition().getId().equals(app.getTeam().getCompetition().getId())
                            &&
                            !"ADVISOR".equals(tm.getRole()))) {
                app.setStatus("INVALIDATED");
                teamApplicationRepository.save(app);
                throw new RuntimeException("该用户已加入该竞赛的其他队伍");
            }

            // 检查是否已经是成员，防止重复添加
            if (teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(app.getTeam().getId()), app.getUser().getUid())
                    .isPresent()) {
                app.setStatus("INVALIDATED");
                teamApplicationRepository.save(app);
                throw new RuntimeException("该用户已经是队伍成员");
            }

            ensureTeamCapacity(app.getTeam());
            app.setStatus("ACCEPTED");

            // 添加成员
            TeamMember member = new TeamMember();
            member.setTeam(app.getTeam());
            member.setUser(app.getUser());

            boolean isTeacher = app.getUser().getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_TEACHER"));
            member.setRole(isTeacher ? "ADVISOR" : "MEMBER");

            teamMemberRepository.save(member);
            // 子表插入不会递增 teams.version，这里显式让聚合根参与写，乐观锁才真正生效
            entityManager.lock(app.getTeam(), LockModeType.OPTIMISTIC_FORCE_INCREMENT);

            // Sync to group
            syncGroupMemberChange(app.getTeam(), app.getUser(), true);

            // 互斥：只有学生受此限制，使同一竞赛的其他待处理申请失效
            if (!isTeacher) {
                List<TeamApplication> otherApps = teamApplicationRepository
                        .findByUserUidAndTeam_Competition_IdAndStatus(
                                app.getUser().getUid(),
                                app.getTeam().getCompetition().getId(),
                                "PENDING");

                for (TeamApplication otherApp : otherApps) {
                    if (!otherApp.getId().equals(app.getId())) {
                        otherApp.setStatus("INVALIDATED");
                        teamApplicationRepository.save(otherApp);

                        notificationService.sendNotification(
                                otherApp.getUser().getUid(),
                                "TEAM",
                                "申请已失效",
                                "您申请加入 " + otherApp.getTeam().getName() + " 的请求已失效，因为您已加入同一竞赛的其他队伍。");
                    }
                }
            }

            // 如果满员自动关闭招募
            checkAndDisableRecruitment(app.getTeam());

            notificationService.sendNotification(
                    app.getUser().getUid(),
                    "TEAM",
                    "申请已通过",
                    "您已成功加入队伍 " + app.getTeam().getName(),
                    app.getTeam() != null ? app.getTeam().getId() : null // targetId for jumping
            );

            // 系统助手发送群聊消息
            chatGroupRepository.findByTeamId(app.getTeam().getId()).ifPresent(group -> {
                String content = "👋 欢迎新成员「"
                        + UserNameUtils.resolveDisplayName(app.getUser())
                        + "」加入队伍！大家打个招呼吧～✨";
                chatService.sendSystemMessage(group.getId(), content);
            });
        } else {
            app.setStatus("REJECTED");
            notificationService.sendNotification(
                    app.getUser().getUid(),
                    "TEAM",
                    "申请被拒绝",
                    "您加入 " + app.getTeam().getName() + " 的申请已被拒绝",
                    app.getTeam().getId() // targetId for jumping
            );
        }
        teamApplicationRepository.save(app);
    }

    // Keep old method for backward compatibility if needed, but prefer applyToTeam
    @Transactional
    public void joinTeam(Long teamId, String userId) {
        // Direct join (maybe for open teams or legacy)
        applyToTeam(teamId, userId, "直接加入");
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void transferCaptain(Long teamId, String newCaptainId, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(requesterId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        // 检查队伍状态是否允许管理
        checkTeamActionAllowed(team, isAdmin);

        if (!team.getCaptain().getUid().equals(requesterId) && !isAdmin) {
            throw new RuntimeException("无权移交队长");
        }

        if (team.getCaptain().getUid().equals(newCaptainId)) {
            return; // Already captain
        }

        User newCaptain = userRepository.findByUid(newCaptainId)
                .orElseThrow(() -> new RuntimeException("新队长用户不存在"));

        // Verify new captain is a member
        TeamMember newCaptainMember = teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(teamId), newCaptainId)
                .orElseThrow(() -> new RuntimeException("新队长必须是队伍成员"));

        // Verify new captain is not an advisor (optional rule, but usually students
        // lead student teams)
        // If your system allows teachers to be captains, remove this check.
        // Assuming captain must be STUDENT based on previous context, but let's just
        // check role in team member
        if ("ADVISOR".equals(newCaptainMember.getRole())) {
            throw new RuntimeException("指导老师不能担任队长");
        }

        // Get old captain member record
        TeamMember oldCaptainMember = teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(teamId), team.getCaptain().getUid())
                .orElseThrow(() -> new RuntimeException("原队长成员记录不存在"));

        // Update roles
        oldCaptainMember.setRole("MEMBER");
        teamMemberRepository.save(oldCaptainMember);

        newCaptainMember.setRole("CAPTAIN");
        teamMemberRepository.save(newCaptainMember);

        // Update team captain reference
        team.setCaptain(newCaptain);
        teamRepository.save(team);

        // 系统助手发送群聊消息
        chatGroupRepository.findByTeamId(teamId).ifPresent(group -> {
            String content = "👑 队长变更：用户「"
                    + UserNameUtils.resolveDisplayName(newCaptain)
                    + "」已接任队长。带领队伍继续前进吧！💪";
            chatService.sendSystemMessage(group.getId(), content);
        });

        // 通知新队长
        notificationService.sendNotification(
                newCaptainId,
                "TEAM",
                "队长移交",
                "您已被任命为队伍 " + team.getName() + " 的新队长。");

        notificationService.sendNotification(
                oldCaptainMember.getUser().getUid(),
                "TEAM",
                "队长移交成功",
                "您已将队伍 " + team.getName() + " 的队长移交给 "
                        + UserNameUtils.resolveDisplayName(newCaptain));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void kickMember(Long teamId, String userId, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(requesterId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        // 检查队伍状态是否允许管理
        checkTeamActionAllowed(team, isAdmin);

        if (!team.getCaptain().getUid().equals(requesterId) && !isAdmin) {
            throw new RuntimeException("无权踢出成员");
        }

        TeamMember member = teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(teamId), userId)
                .orElseThrow(() -> new RuntimeException("成员不存在"));

        if (member.getRole().equals("CAPTAIN")) {
            throw new RuntimeException("不能踢出队长");
        }

        teamMemberRepository.delete(member);

        // Sync to group (this will handle the system message)
        syncGroupMemberChange(team, member.getUser(), false);

        notificationService.sendNotification(
                userId,
                "TEAM",
                "被移出队伍",
                "您已被移出队伍 " + team.getName());
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void leaveTeam(Long teamId, String userId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        TeamMember member = teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(teamId), userId)
                .orElseThrow(() -> new RuntimeException("您不是该队伍成员"));

        if (member.getRole().equals("CAPTAIN")) {
            throw new RuntimeException("队长不能直接退出队伍，请先移交队长或解散队伍");
        }

        // Check if competition ended/registration closed?
        // Usually allowed to leave unless strictly locked.
        // For now, allow leaving.

        teamMemberRepository.delete(member);

        // Sync to group (this will handle the system message)
        syncGroupMemberChange(team, member.getUser(), false);

        // Notify captain
        notificationService.sendNotification(
                team.getCaptain().getUid(),
                "TEAM",
                "成员退出",
                "成员 " + UserNameUtils.resolveDisplayName(member.getUser()) + " 已退出队伍 " + team.getName());
    }

    @Transactional
    public void inviteUser(Long teamId, String uid, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(requesterId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        // 检查队伍状态是否允许管理
        checkTeamActionAllowed(team, isAdmin);

        if (!team.getCaptain().getUid().equals(requesterId) && !isAdmin) {
            throw new RuntimeException("无权邀请成员");
        }

        User invitee = userRepository.findByUid(uid)
                .orElseThrow(() -> new RuntimeException("用户不存在: " + uid));

        if (teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(teamId), invitee.getUid()).isPresent()) {
            throw new RuntimeException("用户已在队伍中");
        }

        // 检查用户是否已参加该竞赛的其他队伍（排除指导老师角色）
        // 只有学生角色（ROLE_STUDENT）受此限制，教师（ROLE_TEACHER）可以指导多个队伍
        boolean isInviteeTeacher = invitee.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_TEACHER"));
        if (!isInviteeTeacher) {
            List<TeamMember> userMemberships = teamMemberRepository.findByUserUid(uid);
            if (userMemberships.stream()
                    .anyMatch(tm -> tm.getTeam().getCompetition().getId().equals(team.getCompetition().getId()) &&
                            !"ADVISOR".equals(tm.getRole()))) {
                throw new RuntimeException("该学生已加入该竞赛的其他队伍");
            }
        }

        // 检查是否已有待处理邀请
        List<TeamApplication> pendingInvites = teamApplicationRepository.findByUserUid(uid);
        if (pendingInvites.stream()
                .anyMatch(a -> a.getTeam().getId().equals(teamId) && "INVITED".equals(a.getStatus()))) {
            throw new RuntimeException("该用户已有待处理的邀请");
        }

        TeamApplication application = new TeamApplication();
        application.setTeam(team);
        application.setUser(invitee);
        application.setMessage("来自 " + UserNameUtils.resolveDisplayName(requester) + " 的邀请");
        application.setStatus("INVITED");
        teamApplicationRepository.save(application);

        notificationService.sendNotification(
                invitee.getUid(),
                "TEAM_INVITATION",
                "队伍邀请",
                "您收到来自队伍 " + team.getName() + " 的邀请",
                teamId);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void respondToInvitation(Long applicationId, String userId, boolean accept) {
        TeamApplication app = teamApplicationRepository.findById(Objects.requireNonNull(applicationId))
                .orElseThrow(() -> new RuntimeException("申请不存在"));

        if (!app.getUser().getUid().equals(userId)) {
            throw new RuntimeException("无权操作");
        }

        if (!"INVITED".equals(app.getStatus())) {
            throw new RuntimeException("非邀请类型");
        }

        if (accept) {
            // 检查该用户是否在收到邀请后已经加入了该竞赛的其他队伍
            boolean isUserTeacher = app.getUser().getRoles().stream()
                    .anyMatch(r -> r.getRoleCode().equals("ROLE_TEACHER"));
            if (!isUserTeacher) {
                List<TeamMember> userMemberships = teamMemberRepository.findByUserUid(app.getUser().getUid());
                if (userMemberships.stream().anyMatch(
                        tm -> tm.getTeam().getCompetition().getId().equals(app.getTeam().getCompetition().getId()) &&
                                !"ADVISOR".equals(tm.getRole()))) {
                    app.setStatus("INVALIDATED");
                    teamApplicationRepository.save(app);
                    throw new RuntimeException("您已加入该竞赛的其他队伍");
                }
            }

            // 检查是否已经是成员，防止重复添加
            if (teamMemberRepository.findByTeamIdAndUserUid(Objects.requireNonNull(app.getTeam().getId()), app.getUser().getUid())
                    .isPresent()) {
                app.setStatus("INVALIDATED");
                teamApplicationRepository.save(app);
                throw new RuntimeException("您已经是队伍成员");
            }

            ensureTeamCapacity(app.getTeam());
            app.setStatus("ACCEPTED");

            TeamMember member = new TeamMember();
            member.setTeam(app.getTeam());
            member.setUser(app.getUser());

            boolean isTeacher = app.getUser().getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_TEACHER"));
            member.setRole(isTeacher ? "ADVISOR" : "MEMBER");

            teamMemberRepository.save(member);
            // 子表插入不会递增 teams.version，这里显式让聚合根参与写，乐观锁才真正生效
            entityManager.lock(app.getTeam(), LockModeType.OPTIMISTIC_FORCE_INCREMENT);

            // Sync to group
            syncGroupMemberChange(app.getTeam(), app.getUser(), true);

            // 互斥：只有学生受此限制，使同一竞赛的其他待处理申请或邀请失效
            if (!isTeacher) {
                List<TeamApplication> otherApps = teamApplicationRepository
                        .findByUserUidAndTeam_Competition_IdAndStatus(
                                app.getUser().getUid(),
                                app.getTeam().getCompetition().getId(),
                                "PENDING");

                // 同时包含邀请
                List<TeamApplication> otherInvites = teamApplicationRepository
                        .findByUserUidAndTeam_Competition_IdAndStatus(
                                app.getUser().getUid(),
                                app.getTeam().getCompetition().getId(),
                                "INVITED");

                java.util.List<TeamApplication> allToInvalidate = new java.util.ArrayList<>(otherApps);
                allToInvalidate.addAll(otherInvites);

                for (TeamApplication otherApp : allToInvalidate) {
                    if (!otherApp.getId().equals(app.getId())) {
                        otherApp.setStatus("INVALIDATED");
                        teamApplicationRepository.save(otherApp);

                        notificationService.sendNotification(
                                otherApp.getUser().getUid(),
                                "TEAM",
                                "已失效",
                                "您在竞赛 " + (otherApp.getTeam() != null ? otherApp.getTeam().getCompetition().getTitle() : "未知")
                                        + " 中的其他申请/邀请已失效，因为您已加入其中一个队伍。");
                    }
                }
            }

            checkAndDisableRecruitment(app.getTeam());

            notificationService.sendNotification(
                    app.getTeam().getCaptain().getUid(),
                    "TEAM",
                    "邀请已接受",
                    UserNameUtils.resolveDisplayName(app.getUser()) + " 已加入您的队伍。");
        } else {
            app.setStatus("REJECTED");
            notificationService.sendNotification(
                    app.getTeam().getCaptain().getUid(),
                    "TEAM",
                    "邀请被拒绝",
                    UserNameUtils.resolveDisplayName(app.getUser()) + " 拒绝了您的邀请。");
        }
        teamApplicationRepository.save(app);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public TeamResponse updateTeam(Long teamId, TeamUpdateRequest request, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(requesterId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        // 检查队伍状态是否允许管理
        checkTeamActionAllowed(team, isAdmin);

        if (!team.getCaptain().getUid().equals(requesterId) && !isAdmin) {
            throw new RuntimeException("无权操作");
        }

        LocalDateTime now = LocalDateTime.now();
        if (!isAdmin && team.getCompetition().getRegEndTime() != null
                && now.isAfter(team.getCompetition().getRegEndTime())) {
            throw new RuntimeException("报名截止后无法修改队伍信息");
        }

        if (request.getName() != null)
            team.setName(request.getName());
        if (request.getSlogan() != null)
            team.setSlogan(request.getSlogan());

        if (request.getIsRecruiting() != null) {
            if (Boolean.TRUE.equals(request.getIsRecruiting())) {
                // 开启招募前检查是否满员
                List<TeamMember> members = teamMemberRepository.findByTeamId(Objects.requireNonNull(team.getId()));
                long studentCount = members.stream()
                        .filter(m -> !m.getRole().equals("ADVISOR"))
                        .count();

                Integer max = team.getCompetition().getMaxParticipants();
                if (max == null)
                    max = 5;

                if (studentCount >= max) {
                    throw new RuntimeException("队伍已满，无法开启招募");
                }
            }
            team.setIsRecruiting(request.getIsRecruiting());
            teamRecruitmentService.syncTeamIsRecruitingStatus(team);
        }

        team = teamRepository.save(team);
        return mapToTeamResponse(team);
    }

    private void checkAndDisableRecruitment(@NonNull Team team) {
        List<TeamMember> members = teamMemberRepository.findByTeamId(Objects.requireNonNull(team.getId()));
        long studentCount = members.stream()
                .filter(m -> !m.getRole().equals("ADVISOR"))
                .count();

        Integer max = team.getCompetition().getMaxParticipants();
        if (max == null)
            max = 5; // Default max

        if (studentCount >= max) {
            team.setIsRecruiting(false);
            teamRepository.save(team);
            teamRecruitmentService.syncTeamIsRecruitingStatus(team);
        }
    }

    // Removed syncRecruitmentStatus method as it is handled by
    // teamRecruitmentService

    public List<UserPublicProfileResponse> searchUsers(String query, String role) {
        String roleCode = null;
        if ("TEACHER".equalsIgnoreCase(role))
            roleCode = "ROLE_TEACHER";
        else if ("STUDENT".equalsIgnoreCase(role))
            roleCode = "ROLE_STUDENT";

        List<User> users;
        try {
            if (roleCode != null) {
                users = userRepository.searchUsers(query, roleCode);
            } else {
                users = userRepository.findAll().stream()
                        .filter(u -> {
                            String keyword = query.toLowerCase();
                            String displayName = UserNameUtils.resolveDisplayName(u).toLowerCase();
                            String realName = u.getProfile() != null && u.getProfile().getRealName() != null
                                    ? u.getProfile().getRealName().toLowerCase()
                                    : "";
                            String email = u.getEmail() != null ? u.getEmail().toLowerCase() : "";
                            return u.getUid().toLowerCase().contains(keyword)
                                    || displayName.contains(keyword)
                                    || realName.contains(keyword)
                                    || email.contains(keyword);
                        })
                        .collect(Collectors.toList());
            }

            return users.stream().map(this::mapToUserPublicProfile).collect(Collectors.toList());
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("搜索用户失败: " + e.getMessage());
        }
    }

    public List<UserPublicProfileResponse> getFriendsToInvite(String userId, String role) {
        List<Friendship> friendships = friendshipRepository.findFriendsByUserId(userId);

        return friendships.stream()
                .map(f -> {
                    User friend = f.getRequester().getUid().equals(userId) ? f.getAddressee() : f.getRequester();
                    return friend;
                })
                .filter(u -> {
                    if (role == null)
                        return true;
                    if ("TEACHER".equalsIgnoreCase(role))
                        return u.getRoles().stream().anyMatch(r -> "ROLE_TEACHER".equals(r.getRoleCode()));
                    if ("STUDENT".equalsIgnoreCase(role))
                        return u.getRoles().stream().anyMatch(r -> "ROLE_STUDENT".equals(r.getRoleCode()));
                    return true;
                })
                .map(this::mapToUserPublicProfile).collect(Collectors.toList());
    }

    private UserPublicProfileResponse mapToUserPublicProfile(User user) {
        if (user == null)
            return null;
        UserPublicProfileResponse p = new UserPublicProfileResponse();
        try {
            p.setUid(user.getUid());
            p.setAvatar(user.getAvatar());
            p.setEmail(user.getEmail());

            if (user.getRoles() != null) {
                p.setRoles(user.getRoles().stream()
                        .map(Role::getRoleCode)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toList()));
            } else {
                p.setRoles(Collections.emptyList());
            }

            p.setLastLoginTime(user.getLastLoginTime());

            try {
                userProfileRepository.findById(user.getUid()).ifPresent(profile -> {
                    p.setRealName(profile.getRealName());
                    p.setNickname(UserNameUtils.resolveDisplayName(
                            profile.getRealName(),
                            user.getNickname(),
                            user.getUid(),
                            p.getRoles()));
                    p.setIntroduction(profile.getIntroduction());
                    p.setCollege(profile.getCollege());
                    p.setMajor(profile.getMajor());
                    p.setGrade(profile.getGrade());
                    p.setTitle(profile.getTitle());
                    p.setSkillTags(profile.getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName()).collect(Collectors.toList()));
                    p.setAwardsHistory(profile.getAwards().stream().map(UserAward::getAwardName).collect(Collectors.toList()));
                    
                    String userUid = user.getUid();
                    if (userUid != null) {
                        recommendationService.populateSkillProfile(
                            userUid,
                            profile,
                            p::setSkillLevels,
                            p::setSkillXP,
                            p::setEndorsements,
                            p::setVerifiedTags,
                            p::setRecommendedTags
                        );
                    }
                    try {
                        if (profile.getUserExpertTags() != null) {
                            p.setExpertTags(profile.getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName())
                                    .collect(Collectors.toList()));
                        }
                    } catch (Exception e) {
                        System.err.println("Error mapping expert tags for user: " + user.getUid());
                    }
                });
            } catch (Exception e) {
                System.err.println("Error mapping profile for user: " + user.getUid());
            }

            if (p.getNickname() == null) {
                p.setNickname(UserNameUtils.resolveDisplayName(null, user.getNickname(), user.getUid(), p.getRoles()));
            }

            // Set friendship status if logged in
            try {
                String currentUserId = SecurityUtils.getCurrentUserId();
                if (currentUserId != null && !currentUserId.equals(user.getUid())) {
                    Optional<Friendship> friendship = friendshipRepository.findFriendshipBetween(currentUserId,
                            user.getUid());
                    if (friendship.isPresent()) {
                        Friendship f = friendship.get();
                        p.setFriendshipStatus(f.getStatus());
                        p.setFriend("ACCEPTED".equals(f.getStatus()));
                        if ("PENDING".equals(f.getStatus()) && f.getRequester().getUid().equals(currentUserId)) {
                            p.setFriendshipStatus("SENT");
                        }
                    } else {
                        p.setFriendshipStatus("NONE");
                        p.setFriend(false);
                    }
                } else {
                    p.setFriendshipStatus("NONE");
                    p.setFriend(false);
                }
            } catch (Exception e) {
                System.err.println("Error mapping friendship for user: " + user.getUid());
            }
        } catch (Exception e) {
            System.err.println("Error mapping user to public profile: " + user.getUid());
            e.printStackTrace();
        }

        return p;
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getAllTeams(boolean includeEnded) {
        List<Team> teams;
        if (SecurityUtils.isDeptAdmin()) {
            Long deptId = SecurityUtils.getCurrentUserDepartmentId();
            teams = teamRepository.findByCompetitionDepartmentId(deptId);
        } else {
            teams = teamRepository.findAll();
        }

        return teams.stream()
                .map(this::mapToTeamResponse)
                .filter(t -> includeEnded || 
                        !Team.STATUS_ENDED.equals(t.getStatus()) ||
                        Team.STATUS_GATHERING.equals(t.getStatus()) ||
                        Team.STATUS_REGISTERED.equals(t.getStatus()) ||
                        Team.STATUS_COMPETING.equals(t.getStatus()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TeamApplicationResponse> getApplications(Long teamId, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(requesterId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        if (!team.getCaptain().getUid().equals(requesterId) && !isAdmin) {
            throw new RuntimeException("无权操作");
        }

        List<TeamApplication> apps = teamApplicationRepository.findByTeamId(Objects.requireNonNull(teamId));

        return apps.stream()
                .sorted((a, b) -> b.getCreateTime().compareTo(a.getCreateTime())) // Latest first
                .map(app -> {
                    TeamApplicationResponse r = new TeamApplicationResponse();
                    r.setId(app.getId());
                    r.setUserUid(app.getUser().getUid());
                    r.setNickname(UserNameUtils.resolveDisplayName(app.getUser()));
                    r.setAvatar(app.getUser().getAvatar());
                    r.setStatus(app.getStatus());
                    r.setMessage(app.getMessage());
                    r.setCreateTime(app.getCreateTime().toString());
                    r.setRoles(app.getUser().getRoles().stream()
                            .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                            .collect(Collectors.toList()));
                    return r;
                }).collect(Collectors.toList());
    }

    @Transactional
    public void submitRegistration(Long teamId, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        // 只有队长可以提交报名
        if (!team.getCaptain().getUid().equals(requesterId)) {
            throw new RuntimeException("只有队长可以提交报名");
        }

        // 检查竞赛状态和报名时间
        Competition comp = team.getCompetition();
        LocalDateTime now = LocalDateTime.now();
        if (comp.getRegStartTime() != null && now.isBefore(comp.getRegStartTime())) {
            throw new RuntimeException("报名尚未开始");
        }
        if (comp.getRegEndTime() != null && now.isAfter(comp.getRegEndTime())) {
            throw new RuntimeException("报名已截止");
        }

        // 只有 GATHERING 状态的队伍可以提交报名
        if (!Team.STATUS_GATHERING.equals(team.getStatus())) {
            throw new RuntimeException("该队伍已在报名流程中或已结束");
        }

        // 直接更新状态为已批准，不再需要管理员审核
        team.setStatus(Team.STATUS_REGISTERED);
        teamRepository.save(team);

        // 报名成功后，停止该队伍的所有招募
        teamRecruitmentService.stopAllRecruitmentsForTeam(Objects.requireNonNull(teamId));

        // 向队长发送确认通知
        notificationService.sendNotification(
                team.getCaptain().getUid(),
                "TEAM",
                "报名成功",
                "您的队伍 " + team.getName() + " 已成功报名参加竞赛 " + comp.getTitle() + "。");

        // 系统助手发送群聊消息
        chatGroupRepository.findByTeamId(teamId).ifPresent(group -> {
            String content = "📢 系统通知：队伍「" + team.getName() + "」已成功报名参加竞赛《" + comp.getTitle() + "》！大家加油！🚀";
            chatService.sendSystemMessage(group.getId(), content);
        });
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "activeRecruitments", allEntries = true)
    })
    public void dissolveTeam(Long teamId, String requesterId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(requesterId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        // 检查队伍状态是否允许管理
        checkTeamActionAllowed(team, isAdmin);

        if (!team.getCaptain().getUid().equals(requesterId) && !isAdmin) {
            throw new RuntimeException("只有队长或管理员可以解散队伍");
        }

        if (Team.STATUS_DISBANDED.equals(team.getStatus())) {
            throw new RuntimeException("队伍已解散");
        }
        if (Team.STATUS_ENDED.equals(team.getStatus())) {
            throw new RuntimeException("已结束的队伍无法解散");
        }

        team.setStatus(Team.STATUS_DISBANDED);
        team.setIsRecruiting(false);
        teamRepository.save(team);

        // 系统助手发送群聊消息
        chatGroupRepository.findByTeamId(teamId).ifPresent(group -> {
            String content = "⚠️ 系统通知：队伍「" + team.getName() + "」已解散。本群聊即将失效。";
            chatService.sendSystemMessage(group.getId(), content);
        });

        // 同步招募状态
        teamRecruitmentService.syncTeamIsRecruitingStatus(team);

        // 通知所有成员
        List<TeamMember> members = teamMemberRepository.findByTeamId(Objects.requireNonNull(teamId));
        for (TeamMember member : members) {
            if (!member.getUser().getUid().equals(requesterId)) {
                notificationService.sendNotification(
                        member.getUser().getUid(),
                        "TEAM",
                        "队伍已解散",
                        "队伍 " + team.getName() + " 已被队长解散。");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<String> getEarnedAwards(String userId) {
        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        return memberships.stream()
                .map(TeamMember::getTeam)
                .filter(t -> {
                    // Check if team is effectively ended
                    String status = t.getStatus();
                    if (Team.STATUS_REGISTERED.equals(status)) {
                        Competition comp = t.getCompetition();
                        return comp.getCompEndTime() != null && LocalDateTime.now().isAfter(comp.getCompEndTime());
                    }
                    return Team.STATUS_ENDED.equals(status);
                })
                .filter(t -> t.getAward() != null && !t.getAward().isEmpty())
                .map(t -> t.getCompetition().getTitle() + ": " + t.getAward())
                .collect(Collectors.toList());
    }

    /**
     * 人数上限校验：队伍当前学生成员（不含指导老师）达到竞赛 maxParticipants 时拒绝入队。
     * 与 {@link #checkTeamActionAllowed} 不同，这是并发安全的最后一道闸门，必须配合
     * 队伍聚合根的 {@code OPTIMISTIC_FORCE_INCREMENT} 一起使用。
     */
    private void ensureTeamCapacity(Team team) {
        if (team == null || team.getCompetition() == null) {
            return;
        }
        Integer max = team.getCompetition().getMaxParticipants();
        if (max == null || max <= 0) {
            return;
        }
        long currentMembers = teamMemberRepository.countByTeamIdAndRoleNot(team.getId(), "ADVISOR");
        if (currentMembers >= max) {
            throw new RuntimeException("队伍人数已达上限（上限 " + max + " 人）");
        }
    }

    public void checkTeamActionAllowed(Team team, boolean isAdmin) {
        if (isAdmin) return;

        String status = team.getStatus();
        LocalDateTime now = LocalDateTime.now();
        Competition comp = team.getCompetition();

        // 1. Calculate effective status
        String effectiveStatus = status;
        if (Team.STATUS_GATHERING.equals(status)) {
            if (comp.getRegEndTime() != null && now.isAfter(comp.getRegEndTime())) {
                effectiveStatus = Team.STATUS_NOT_REGISTERED;
            }
        }

        // 2. Check if action is allowed
        if (Team.STATUS_NOT_REGISTERED.equals(effectiveStatus)) {
            throw new RuntimeException("队伍未报名成功且报名已截止，无法进行此操作");
        }
        if (Team.STATUS_REJECTED.equals(effectiveStatus)) {
            throw new RuntimeException("报名已被驳回，无法进行此操作");
        }
        if (Team.STATUS_ENDED.equals(effectiveStatus)) {
            throw new RuntimeException("竞赛已结束，无法进行此操作");
        }
        if (Team.STATUS_DISBANDED.equals(effectiveStatus)) {
            throw new RuntimeException("队伍已解散，无法进行此操作");
        }
    }

    private TeamResponse mapToTeamResponse(Team team) {
        if (team == null)
            return null;
        TeamResponse response = new TeamResponse();
        response.setId(team.getId());
        response.setName(team.getName());
        response.setSlogan(team.getSlogan());

        // Status Logic
        String effectiveStatus = team.getStatus();
        LocalDateTime now = LocalDateTime.now();
        Competition comp = team.getCompetition();

        if (comp == null) {
            // If competition is missing, we can't do much. Just return basic team info.
            response.setStatus(effectiveStatus);
            return response;
        }

        // 1. GATHERING -> NOT_REGISTERED if deadline passed
        if (Team.STATUS_GATHERING.equals(effectiveStatus)) {
            if (comp.getRegEndTime() != null && now.isAfter(comp.getRegEndTime())) {
                effectiveStatus = Team.STATUS_NOT_REGISTERED;
            }
        }

        // 2. APPROVED -> COMPETING -> ENDED transitions based on competition
        // time/status
        if (Team.STATUS_REGISTERED.equals(effectiveStatus) || Team.STATUS_COMPETING.equals(effectiveStatus)) {
            // Check competition status first
            if (Competition.STATUS_ENDED.equals(comp.getStatus()) ||
                    Competition.STATUS_RESULT_ANNOUNCED.equals(comp.getStatus())) {
                effectiveStatus = Team.STATUS_ENDED;
            } else if (comp.getCompEndTime() != null && !now.isBefore(comp.getCompEndTime())) {
                effectiveStatus = Team.STATUS_ENDED;
            } else if (comp.getCompStartTime() != null && !now.isBefore(comp.getCompStartTime())) {
                effectiveStatus = Team.STATUS_COMPETING;
            }
        }

        response.setStatus(effectiveStatus);

        // 比赛结束后或报名截止后强制不显示招募中
        boolean registrationClosed = false;
        if (comp.getRegEndTime() != null && now.isAfter(comp.getRegEndTime())) {
            registrationClosed = true;
        }
        if (!registrationClosed
                && !List.of(Competition.STATUS_PUBLISHED, Competition.STATUS_REGISTRATION).contains(comp.getStatus())) {
            registrationClosed = true;
        }

        boolean effectivelyEnded = Team.STATUS_ENDED.equals(effectiveStatus) ||
                Team.STATUS_DISBANDED.equals(effectiveStatus) ||
                Team.STATUS_NOT_REGISTERED.equals(effectiveStatus);

        // Check if team is full
        List<TeamMember> members = teamMemberRepository.findByTeamId(Objects.requireNonNull(team.getId()));
        team.setMembers(members);
        boolean isFull = members != null && comp.getMaxParticipants() != null
                && members.size() >= comp.getMaxParticipants();

        boolean hasActiveRecruitment = !teamRecruitmentRepository
                .findByTeamIdAndStatus(Objects.requireNonNull(team.getId()), 1)
                .isEmpty();

        if (effectivelyEnded || registrationClosed || isFull) {
            response.setIsRecruiting(false);
        } else {
            response.setIsRecruiting(hasActiveRecruitment);
        }

        // Always set award if available
        if (team.getAward() != null) {
            response.setAward(team.getAward());
        }

        // Competition Results - show if competition is in RESULT_ANNOUNCED or ENDED
        // state
        // or if the team itself is in COMPETING/ENDED state, or if they have an award
        boolean showResults = Competition.STATUS_RESULT_ANNOUNCED.equals(comp.getStatus()) ||
                Competition.STATUS_ENDED.equals(comp.getStatus()) ||
                Team.STATUS_COMPETING.equals(effectiveStatus) ||
                Team.STATUS_ENDED.equals(effectiveStatus) ||
                team.getAward() != null;

        if (showResults) {
            workRepository.findByTeamId(team.getId()).ifPresent(work -> {
                response.setWorkTitle(work.getTitle());
                response.setWorkStatus(work.getStatus());
                // Only show score if it's been graded (not null)
                if (work.getScore() != null) {
                    response.setScore(work.getScore());
                }
            });
        }

        response.setCompetitionId(comp.getId());
        response.setCompetitionTitle(comp.getTitle());
        response.setRegStartTime(comp.getRegStartTime());
        response.setRegEndTime(comp.getRegEndTime());
        response.setMaxParticipants(comp.getMaxParticipants());

        User captain = members == null ? null : members.stream()
                .filter(member -> member != null && "CAPTAIN".equals(member.getRole()))
                .map(TeamMember::getUser)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(team.getCaptain());

        if (captain != null) {
            response.setCaptainUid(captain.getUid());
            response.setCaptainName(UserNameUtils.resolveDisplayName(captain));
            response.setCaptainAvatar(captain.getAvatar());
            try {
                response.setCaptainRoles(captain.getRoles().stream()
                        .filter(Objects::nonNull)
                        .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                        .collect(Collectors.toList()));
            } catch (Exception e) {
                // Handle potential LazyInitializationException
            }
        }

        // Remove duplicate response.setIsRecruiting(team.getIsRecruiting()); line
        // It's already handled above with effectivelyEnded logic

        // Add chat group ID if exists
        try {
            chatGroupRepository.findByTeamId(team.getId())
                    .ifPresent(group -> response.setChatGroupId(group.getId()));
        } catch (Exception e) {
            // Handle potential issues
        }

        if (members != null) {
            List<TeamMemberResponse> memberResponses = members.stream()
                    .filter(member -> member != null && member.getUser() != null)
                    .map(member -> {
                        TeamMemberResponse mr = new TeamMemberResponse();
                        mr.setUid(member.getUser().getUid());
                        mr.setNickname(UserNameUtils.resolveDisplayName(member.getUser()));
                        mr.setAvatar(member.getUser().getAvatar());
                        mr.setEmail(member.getUser().getEmail());
                        mr.setRole(member.getRole());
                        try {
                            mr.setRoles(member.getUser().getRoles().stream()
                                    .filter(Objects::nonNull)
                                    .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
                                    .collect(Collectors.toList()));
                        } catch (Exception e) {
                            // Handle potential LazyInitializationException
                        }
                        try {
                            UserTagProfileDto tagProfile = unifiedTagService.getUserTagProfile(member.getUser().getUid());
                            mr.setTagProfile(tagProfile);
                            mr.setSelectedCapabilities(tagProfile.getSelectedCapabilities());
                        } catch (Exception e) {
                            // Keep member basic info even if tag profile lookup fails
                        }
                        return mr;
                    }).collect(Collectors.toList());

            response.setMembers(memberResponses);
        }
        return response;
    }

    private void syncGroupMemberChange(Team team, User user, boolean isAdd) {
        java.util.Optional<ChatGroup> groupOpt = chatGroupRepository.findByTeamId(Objects.requireNonNull(team.getId()));
        if (groupOpt.isPresent()) {
            ChatGroup group = groupOpt.get();
            if (isAdd) {
                // Add to group
                if (!chatGroupMemberRepository.existsByGroupIdAndUserUid(Objects.requireNonNull(group.getId()), user.getUid())) {
                    ChatGroupMember gm = new ChatGroupMember();
                    gm.setGroup(group);
                    gm.setUser(user);
                    gm.setRole("MEMBER");
                    chatGroupMemberRepository.save(gm);

                    // 系统助手发送群聊消息
                    String content = "👋 欢迎新成员「" + UserNameUtils.resolveDisplayName(user)
                            + "」加入队伍！大家打个招呼吧～✨";
                    chatService.sendSystemMessage(group.getId(), content);
                }
            } else {
                // Remove from group
                java.util.Optional<ChatGroupMember> gmOpt = chatGroupMemberRepository
                        .findByGroupIdAndUserUid(Objects.requireNonNull(group.getId()), user.getUid());
                if (gmOpt.isPresent()) {
                    chatGroupMemberRepository.delete(Objects.requireNonNull(gmOpt.get()));
                    // 系统助手发送群聊消息
                    String content = "🚪 成员变动：用户「" + UserNameUtils.resolveDisplayName(user)
                            + "」已离开队伍。";
                    chatService.sendSystemMessage(group.getId(), content);
                }
            }
        }
    }

    // Removed old sendMessageToGroup as it's replaced by
    // chatService.sendSystemMessage
}
