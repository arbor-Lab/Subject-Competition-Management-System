package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.TeamRecruitment;
import com.example.subject_competition_management_system.repository.ChatGroupRepository;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 状态维护服务，负责确保竞赛、队伍和招募信息的状态与当前时间对齐。
 * 解决离线期间错过状态变更时间点的问题。
 */
@Service
public class StatusMaintenanceService {

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamRecruitmentRepository recruitmentRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    /**
     * 全量检查并对齐所有状态。
     * 建议在应用启动时和定时任务中调用。
     */
    @Transactional
    public void alignAllStatuses() {
        LocalDateTime now = LocalDateTime.now();
        System.out.println("[StatusMaintenance] Starting full status alignment at " + now);

        // 1. 对齐竞赛状态
        alignCompetitionStatuses(now);

        // 2. 对齐队伍和招募状态
        alignTeamAndRecruitmentStatuses(now);

        System.out.println("[StatusMaintenance] Status alignment completed.");
    }

    private void alignCompetitionStatuses(LocalDateTime now) {
        List<Competition> competitions = competitionRepository.findAll();
        for (Competition c : competitions) {
            String currentStatus = c.getStatus();
            String targetStatus = currentStatus;

            // 根据时间轴自动推断目标状态
            if (c.getRegEndTime() != null && now.isAfter(c.getRegEndTime())) {
                // 如果报名已结束，但状态还是发布中或报名中，则推进到“准备中”
                if (Competition.STATUS_PUBLISHED.equals(currentStatus) || 
                    Competition.STATUS_REGISTRATION.equals(currentStatus)) {
                    targetStatus = Competition.STATUS_PREPARING;
                }
            } else if (c.getRegStartTime() != null && now.isAfter(c.getRegStartTime()) && now.isBefore(c.getRegEndTime())) {
                // 如果在报名时间内，但状态还是发布中，则推进到“报名中”
                if (Competition.STATUS_PUBLISHED.equals(currentStatus)) {
                    targetStatus = Competition.STATUS_REGISTRATION;
                }
            }

            if (!targetStatus.equals(currentStatus)) {
                c.setStatus(targetStatus);
                competitionRepository.save(c);
                System.out.println("[StatusMaintenance] Competition [" + c.getTitle() + "] status corrected: " + currentStatus + " -> " + targetStatus);
            }
        }
    }

    private void alignTeamAndRecruitmentStatuses(LocalDateTime now) {
        // 查找所有所属竞赛已截止报名或已进入后续阶段的活跃招募
        List<Competition> expiredCompetitions = competitionRepository.findAll().stream()
                .filter(c -> (c.getRegEndTime() != null && c.getRegEndTime().isBefore(now)) || 
                             !List.of(Competition.STATUS_PUBLISHED, Competition.STATUS_REGISTRATION).contains(c.getStatus()))
                .toList();

        for (Competition comp : expiredCompetitions) {
            List<Team> teams = teamRepository.findByCompetitionId(comp.getId());
            for (Team team : teams) {
                // 这里按“竞赛结束报名”这一事件统一收口，避免队伍状态和招募状态各自滞后。
                // 1. 停止过期招募（如果招募仍在进行中）
                List<TeamRecruitment> activeRecruitments = recruitmentRepository.findByTeamIdAndStatus(team.getId(), 1);
                if (!activeRecruitments.isEmpty()) {
                    for (TeamRecruitment tr : activeRecruitments) {
                        tr.setStatus(0);
                    }
                    recruitmentRepository.saveAll(activeRecruitments);
                    System.out.println("[StatusMaintenance] Stopped recruitments for team [" + team.getName() + "] due to competition status/deadline.");
                }

                // 2. 更新队伍内部的招募标志位
                if (Boolean.TRUE.equals(team.getIsRecruiting())) {
                    team.setIsRecruiting(false);
                    teamRepository.save(team);
                }

                // 3. 处理未成功报名的队伍
                if (Team.STATUS_GATHERING.equals(team.getStatus())) {
                    // 只有仍停留在组队中的队伍才会被回写成“未报名成功”，已报名或已完结队伍不受影响。
                    team.setStatus(Team.STATUS_NOT_REGISTERED);
                    teamRepository.save(team);
                    System.out.println("[StatusMaintenance] Team [" + team.getName() + "] marked as NOT_REGISTERED.");

                    // 发送系统通知给所有成员
                    List<TeamMember> members = teamMemberRepository.findByTeamId(team.getId());
                    String title = "队伍报名截止通知";
                    String content = String.format("您的队伍「%s」因未能在竞赛《%s》报名截止前提交报名，已被系统标记为“未报名成功”。", 
                        team.getName(), comp.getTitle());
                    
                    for (TeamMember member : members) {
                        notificationService.sendNotification(
                            member.getUser().getUid(),
                            "TEAM",
                            title,
                            content,
                            team.getId()
                        );
                    }

                    // 如果有群聊，发送系统消息
                    chatGroupRepository.findByTeamId(team.getId()).ifPresent(group -> {
                        // 群消息用于补足站内通知，保证队伍成员在协作场景里也能看到状态变更。
                        String chatContent = String.format("⚠️ 系统通知：由于报名截止，队伍「%s」未能成功报名参加竞赛《%s》。招募已自动关闭。", 
                            team.getName(), comp.getTitle());
                        chatService.sendSystemMessage(group.getId(), chatContent);
                    });
                }
            }
        }
    }
}
