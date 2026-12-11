package com.example.subject_competition_management_system.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeamRecruitmentScheduler {

    @Autowired
    private StatusMaintenanceService statusMaintenanceService;

    /**
     * 每小时检查一次已截止报名的竞赛，并清理其相关的招募信息。
     * 同时更新未报名成功的队伍状态。
     */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void cleanExpiredRecruitments() {
        statusMaintenanceService.alignAllStatuses();
    }
}
