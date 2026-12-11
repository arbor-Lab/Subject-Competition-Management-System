package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.appeal.AppealRequest;
import com.example.subject_competition_management_system.dto.appeal.AppealResponse;
import com.example.subject_competition_management_system.entity.Appeal;
import com.example.subject_competition_management_system.entity.Work;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.repository.AppealRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.ReviewRepository;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AppealService {

    @Autowired
    private AppealRepository appealRepository;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ChatService chatService;

    @Transactional
    public AppealResponse createAppeal(AppealRequest request, String studentId) {
        Work work = workRepository.findById(Objects.requireNonNull(request.getWorkId()))
                .orElseThrow(() -> new RuntimeException("作品不存在"));

        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new RuntimeException("申诉理由不能为空");
        }

        User student = userRepository.findByUid(studentId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // Check if student is the captain of the team
        boolean isCaptain = work.getTeam().getCaptain().getUid().equals(studentId);

        if (!isCaptain) {
            // Check if student is a member to provide a better error message
            boolean isMember = teamMemberRepository.findByTeamIdAndUserUid(work.getTeam().getId(), studentId)
                    .isPresent();
            if (isMember) {
                throw new RuntimeException("只有队长有权发起申诉，请提醒队长进行操作");
            } else {
                throw new RuntimeException("您不是该队伍成员，无权发起申诉");
            }
        }

        // Block duplicate active appeals for the same work
        List<Appeal> existingAppeals = appealRepository.findByWorkId(work.getId()).stream()
                .filter(a -> "PENDING".equals(a.getStatus()) || "PROCESSING".equals(a.getStatus()))
                .collect(Collectors.toList());
        if (!existingAppeals.isEmpty()) {
            throw new RuntimeException("该作品已有正在处理中的申诉");
        }

        Appeal appeal = new Appeal();
        appeal.setWork(work);
        appeal.setStudent(student);
        appeal.setReason(request.getReason().trim());
        appeal.setFileUrl(request.getFileUrl());
        appeal.setStatus("PENDING");

        appeal = appealRepository.save(appeal);

        // Notify admins
        // This is simplified, in a real system we might notify department admins

        return mapToResponse(appeal);
    }

    @Transactional
    public void remindCaptainToAppeal(Long workId, String studentId) {
        Work work = workRepository.findById(Objects.requireNonNull(workId))
                .orElseThrow(() -> new RuntimeException("作品不存在"));

        User student = userRepository.findByUid(studentId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // Check if student is a member of the team
        boolean isMember = teamMemberRepository.findByTeamIdAndUserUid(work.getTeam().getId(), studentId).isPresent();
        if (!isMember) {
            throw new RuntimeException("您不是该队伍成员，无权发起提醒");
        }

        User captain = work.getTeam().getCaptain();
        if (captain.getUid().equals(studentId)) {
            throw new RuntimeException("您是队长，请直接发起申诉");
        }

        // Notify captain
        notificationService.sendNotification(
                captain.getUid(),
                "APPEAL_REMIND",
                "队员提醒申诉",
                "队员 " + UserNameUtils.resolveDisplayName(student) +
                        " 提醒您为作品《" + work.getTitle() + "》发起申诉。",
                work.getId());

        // Send system message to team chat group
        chatGroupRepository.findByTeamId(work.getTeam().getId()).ifPresent(group -> {
            String content = "🔔 申诉提醒：队员 " + UserNameUtils.resolveDisplayName(student)
                    +
                    " 提醒队长为作品《" + work.getTitle() + "》发起申诉。";
            chatService.sendSystemMessage(group.getId(), content);
        });
    }

    @Transactional(readOnly = true)
    public List<AppealResponse> getAllAppeals() {
        return appealRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<AppealResponse> getAssignedAppeals(String arbitratorId) {
        return appealRepository.findByArbitratorUidOrderByCreateTimeDesc(arbitratorId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public AppealResponse handleAppeal(Long appealId, String status, String feedback) {
        Appeal appeal = appealRepository.findById(Objects.requireNonNull(appealId))
                .orElseThrow(() -> new RuntimeException("申诉记录不存在"));

        appeal.setStatus(status);
        appeal.setAdminFeedback(feedback);

        appeal = appealRepository.save(appeal);

        // Notify student
        notificationService.sendNotification(
                appeal.getStudent().getUid(),
                "APPEAL",
                "申诉结果通知",
                "您的作品申诉已处理，状态: " + status + "。反馈: " + feedback);

        // 系统助手发送群聊消息
        final Appeal finalAppeal = appeal;
        chatGroupRepository.findByTeamId(appeal.getWork().getTeam().getId()).ifPresent(group -> {
            String content = "⚖️ 申诉动态：作品《" + finalAppeal.getWork().getTitle() + "》的申诉已处理。状态: " + status + "。";
            chatService.sendSystemMessage(group.getId(), content);
        });

        return mapToResponse(appeal);
    }

    @Transactional
    public AppealResponse assignArbitrator(Long appealId, String arbitratorId) {
        Appeal appeal = appealRepository.findById(Objects.requireNonNull(appealId))
                .orElseThrow(() -> new RuntimeException("申诉记录不存在"));

        User arbitrator = userRepository.findByUid(arbitratorId)
                .orElseThrow(() -> new RuntimeException("评委不存在"));

        // 1. 角色检查：只能指派老师作为仲裁专家
        boolean isArbitratorEligible = arbitrator.getRoles().stream()
                .anyMatch(role -> role.getRoleCode().equals("ROLE_TEACHER") || role.getRoleCode().equals("ROLE_EXPERT"));
        if (!isArbitratorEligible) {
            throw new RuntimeException("只能指派教师或专家作为仲裁专家");
        }

        // 2. 回避规则：利益相关检查
        // 获取作品关联的队伍及其成员
        Work work = appeal.getWork();
        User captain = work.getTeam().getCaptain();
        List<TeamMember> members = teamMemberRepository.findByTeamId(work.getTeam().getId());

        // 获取仲裁专家的学院
        String arbitratorCollege = arbitrator.getProfile() != null ? arbitrator.getProfile().getCollege() : null;

        if (arbitratorCollege != null) {
            // 检查队长是否属于同一学院
            if (captain.getProfile() != null && arbitratorCollege.equals(captain.getProfile().getCollege())) {
                throw new RuntimeException("指派失败：仲裁专家与参赛队队长属于同一学院，违反回避规则");
            }

            // 检查队员是否属于同一学院
            for (TeamMember member : members) {
                if (member.getUser().getProfile() != null
                        && arbitratorCollege.equals(member.getUser().getProfile().getCollege())) {
                    throw new RuntimeException("指派失败：仲裁专家与参赛队成员属于同一学院，违反回避规则");
                }
            }
        }

        // 3. 回避规则：原评审专家检查
        boolean alreadyReviewed = reviewRepository.findByWorkId(work.getId()).stream()
                .anyMatch(review -> review.getJudge().getUid().equals(arbitratorId));
        if (alreadyReviewed) {
            throw new RuntimeException("指派失败：该专家已参与过此作品的初评，无法作为仲裁专家");
        }

        appeal.setArbitrator(arbitrator);
        appeal.setStatus("PROCESSING");

        appeal = appealRepository.save(appeal);

        // Notify arbitrator
        notificationService.sendNotification(
                arbitratorId,
                "APPEAL_ASSIGNMENT",
                "新仲裁任务指派",
                "您已被指派处理作品 " + appeal.getWork().getTitle() + " 的申诉仲裁，请尽快处理。");

        return mapToResponse(appeal);
    }

    @Transactional
    public AppealResponse submitArbitrationReview(Long appealId, AppealRequest request, String arbitratorId) {
        Appeal appeal = appealRepository.findById(Objects.requireNonNull(appealId))
                .orElseThrow(() -> new RuntimeException("申诉记录不存在"));

        if (appeal.getArbitrator() == null || !appeal.getArbitrator().getUid().equals(arbitratorId)) {
            throw new RuntimeException("您不是该申诉的指派仲裁专家");
        }

        // Update appeal status
        appeal.setStatus("RESOLVED");
        appeal.setAdminFeedback("仲裁专家意见: " + request.getReason());

        appeal = appealRepository.save(appeal);

        // Notify student
        notificationService.sendNotification(
                appeal.getStudent().getUid(),
                "APPEAL",
                "申诉仲裁完成",
                "您的作品 '" + appeal.getWork().getTitle() + "' 的申诉已由仲裁专家处理完成。");

        // 系统助手发送群聊消息
        final Appeal finalAppeal = appeal;
        chatGroupRepository.findByTeamId(appeal.getWork().getTeam().getId()).ifPresent(group -> {
            String content = "⚖️ 申诉动态：作品《" + finalAppeal.getWork().getTitle() + "》的申诉已由仲裁专家处理完成。";
            chatService.sendSystemMessage(group.getId(), content);
        });

        return mapToResponse(appeal);
    }

    private AppealResponse mapToResponse(Appeal appeal) {
        AppealResponse response = new AppealResponse();
        response.setId(appeal.getId());
        response.setWorkId(appeal.getWork().getId());
        response.setWorkTitle(appeal.getWork().getTitle());
        response.setStudentId(appeal.getStudent().getUid());
        response.setStudentName(UserNameUtils.resolveDisplayName(appeal.getStudent()));
        response.setReason(appeal.getReason());
        response.setFileUrl(appeal.getFileUrl());
        response.setStatus(appeal.getStatus());
        response.setAdminFeedback(appeal.getAdminFeedback());
        if (appeal.getArbitrator() != null) {
            response.setArbitratorId(appeal.getArbitrator().getUid());
            response.setArbitratorName(UserNameUtils.resolveDisplayName(appeal.getArbitrator()));
        }
        response.setCreateTime(appeal.getCreateTime());
        return response;
    }
}
