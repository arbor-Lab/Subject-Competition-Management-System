package com.example.subject_competition_management_system.runner;

import com.example.subject_competition_management_system.service.StatusMaintenanceService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@org.springframework.core.annotation.Order(2)
public class TeamStatusSyncRunner implements CommandLineRunner {

    private final StatusMaintenanceService statusMaintenanceService;

    public TeamStatusSyncRunner(StatusMaintenanceService statusMaintenanceService) {
        System.out.println(">>> [TeamStatusSyncRunner] Bean created.");
        this.statusMaintenanceService = statusMaintenanceService;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        System.out.println("Starting Startup Status Alignment...");

        // 执行全量对齐逻辑，弥补关机期间错过的定时任务
        statusMaintenanceService.alignAllStatuses();

        System.out.println("Startup Status Alignment completed.");
    }
}
