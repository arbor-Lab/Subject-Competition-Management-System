package com.example.subject_competition_management_system.runner;

import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import com.example.subject_competition_management_system.service.RecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(prefix = "app.seed", name = "startup-enabled", havingValue = "true")
@Order(3) // Run after DataInitializer
public class CompetitionDataFixer implements CommandLineRunner {

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        System.out.println(">>> [CompetitionDataFixer] Starting data correction...");

        // 1. 校正所有竞赛的标签和类型
        fixCompetitions();

        // 2. 诊断林军 (2021033004) 的数据情况
        diagnoseUser("2021033004");

        // 3. 强制触发一次全量 XP 同步
        System.out.println(">>> [CompetitionDataFixer] Re-syncing all users XP...");
        recommendationService.syncAllUsersAwardXP();

        System.out.println(">>> [CompetitionDataFixer] Data correction completed.");
    }

    private void fixCompetitions() {
        List<Competition> competitions = competitionRepository.findAll();
        for (Competition c : competitions) {
            String title = c.getTitle();
            Set<ExpertTag> expertTags = c.getExpertTags();
            if (expertTags == null) expertTags = new HashSet<>();
            
            boolean modified = false;

            // 2. 语义匹配到具体技能 (Title semantic matching to specific skills)
            
            // AI -> 机器学习/深度学习
            if (title.contains("人工智能") || title.contains("AI") || title.contains("深度学习") || title.contains("机器学习")) {
                if (addTagByName(expertTags, "机器学习")) modified = true;
                if (c.getType() == null || c.getType().contains("人工智能")) { c.setType("算法与智能"); modified = true; }
            }

            // 软件 -> Java/Vue.js
            if (title.contains("程序设计") || title.contains("软件") || title.contains("蓝桥杯") || title.contains("移动开发")) {
                if (addTagByName(expertTags, "Java")) modified = true;
                if (c.getType() == null || c.getType().contains("软件工程")) { c.setType("构建与架构"); modified = true; }
            }

            // 电子 -> 单片机/STM32
            if (title.contains("电子设计") || title.contains("嵌入式") || title.contains("单片机") || title.contains("机器人") || title.contains("智能车")) {
                if (addTagByName(expertTags, "单片机")) modified = true;
                if (c.getType() == null || c.getType().contains("电子设计")) { c.setType("硬件与物理"); modified = true; }
            }

            if (modified) {
                competitionRepository.save(c);
                System.out.println("Fixed Competition Tags/Type: " + title);
            }
        }
    }

    private boolean addTagByName(Set<ExpertTag> tags, String tagName) {
        if (tags.stream().anyMatch(t -> t.getName().equalsIgnoreCase(tagName))) return false;
        Optional<ExpertTag> tagOpt = expertTagRepository.findByName(tagName);
        if (tagOpt.isPresent()) {
            tags.add(tagOpt.get());
            return true;
        }
        return false;
    }

    private void diagnoseUser(String userId) {
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(userId);
        if (profileOpt.isPresent()) {
            UserProfile p = profileOpt.get();
            System.out.println("--- [CompetitionDataFixer] Diagnostic for User: " + userId + " (" + p.getRealName() + ") ---");
            
            if (p.getAwards() != null) {
                System.out.println("Awards found: " + p.getAwards().stream().map(UserAward::getAwardName).collect(Collectors.toList()));
            }

            // Force clear and re-sync
            recommendationService.syncUserAwardXP(p);
            
            // Verification
            UserProfile updated = userProfileRepository.findByUserId(userId).get();
            System.out.println("After sync, User Expert Tags: " + updated.getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName() + ":" + ut.getXp()).collect(Collectors.toList()));
        }
    }
}
