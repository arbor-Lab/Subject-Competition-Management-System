package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamRecruitment;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service for scheduled tasks.
 */
@Service
public class ScheduledTaskService {
    private static final Logger logger = LoggerFactory.getLogger(ScheduledTaskService.class);

    @Autowired
    private TeamRecruitmentRepository recruitmentRepository;

    @Autowired
    private TeamRepository teamRepository;

    /**
     * Automatically stop recruitments for competitions where registration has
     * ended.
     * Runs every hour.
     */
    // @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public void autoStopEndedRecruitments() {
        logger.info("Starting scheduled task: autoStopEndedRecruitments");
        LocalDateTime now = LocalDateTime.now();

        // Find all active recruitments
        List<TeamRecruitment> activeRecruitments = recruitmentRepository.findByStatusOrderByCreateTimeDesc(1);

        int count = 0;
        for (TeamRecruitment recruitment : activeRecruitments) {
            Team team = recruitment.getTeam();
            com.example.subject_competition_management_system.entity.Competition comp = team.getCompetition();

            boolean registrationClosed = Competition.STATUS_PREPARING.equals(comp.getStatus()) ||
                    Competition.STATUS_ENDED.equals(comp.getStatus()) ||
                    Competition.STATUS_CANCELLED.equals(comp.getStatus());

            if (!registrationClosed && comp.getRegEndTime() != null && now.isAfter(comp.getRegEndTime())) {
                registrationClosed = true;
            }

            if (registrationClosed) {
                logger.info("Stopping recruitment for team {} as competition registration has ended", team.getName());
                recruitment.setStatus(0);
                recruitmentRepository.save(recruitment);

                team.setIsRecruiting(false);
                teamRepository.save(team);
                count++;
            }
        }

        if (count > 0) {
            logger.info("Successfully stopped {} recruitments", count);
        }
    }
}
