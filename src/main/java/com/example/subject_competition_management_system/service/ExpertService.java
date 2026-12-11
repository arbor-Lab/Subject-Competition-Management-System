package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ExpertService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private CompetitionService competitionService;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    /**
     * Find experts (teachers) that match the tags of a specific competition.
     */
    @Transactional(readOnly = true)
    public List<UserPublicProfileResponse> findMatchingExperts(Long competitionId) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(competitionId))
                .orElseThrow(() -> new RuntimeException("Competition not found"));

        if (recommendationService.getCompetitionDomainNames(competition).isEmpty()
                && recommendationService.getCompetitionCapabilityNames(competition).isEmpty()) {
            return List.of();
        }

        // Find all teachers and external experts
        List<User> potentialExperts = userRepository.findAll().stream()
                .filter(u -> u.getRoles().stream()
                        .anyMatch(r -> r.getRoleCode().equals("ROLE_TEACHER") || r.getRoleCode().equals("ROLE_EXPERT")))
                .collect(Collectors.toList());

        if (potentialExperts.isEmpty()) {
            return List.of();
        }

        return potentialExperts.stream()
                .filter(expert -> expert != null && expert.getProfile() != null)
                .map(expert -> {
                    UserPublicProfileResponse response = mapToUserPublicProfileResponse(expert);
                    MatchResult result = calculateExpertMatch(expert, competition);
                    response.setMatchScore(result.score);
                    response.setMatchReason(result.reason);
                    return response;
                })
                .filter(response -> response.getMatchScore() > 0)
                .sorted((a, b) -> Double.compare(b.getMatchScore(), a.getMatchScore()))
                .collect(Collectors.toList());
    }

    /**
     * Find competitions that match an expert's tags.
     */
    @Transactional(readOnly = true)
    public List<CompetitionResponse> findMatchingCompetitions(String expertUserId) {
        User expert = userRepository.findByUid(expertUserId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 特殊处理：如果是评审机器人，仅返回处于评审中的竞赛
        if (com.example.subject_competition_management_system.config.ReviewRobotInitializer.ROBOT_UID.equals(expertUserId)) {
            List<Competition> reviewableCompetitions = competitionRepository.findAll().stream()
                .filter(c -> Competition.STATUS_REVIEWING.equals(c.getStatus()))
                .collect(Collectors.toList());
            
            return reviewableCompetitions.stream()
                .map(comp -> {
                    CompetitionResponse response = competitionService.mapToResponse(comp);
                    response.setMatchScore(1.0); // 机器人全匹配
                    response.setMatchReason("系统评审机器人拥有全局评审权限");
                    return response;
                })
                .collect(Collectors.toList());
        }

        if (expert.getProfile() == null) {
            return List.of();
        }

        List<Competition> activeCompetitions = competitionRepository.findActiveCompetitions(null);

        return activeCompetitions.stream()
                .map(comp -> {
                    CompetitionResponse response = competitionService.mapToResponse(comp);
                    MatchResult result = calculateCompetitionMatch(comp, expert);
                    response.setMatchScore(result.score);
                    response.setMatchReason(result.reason);
                    return response;
                })
                .filter(response -> response.getMatchScore() > 0)
                .sorted((a, b) -> Double.compare(b.getMatchScore(), a.getMatchScore()))
                .collect(Collectors.toList());
    }

    private static class MatchResult {
        double score;
        String reason;

        MatchResult(double score, String reason) {
            this.score = score;
            this.reason = reason;
        }
    }

    private MatchResult calculateExpertMatch(User teacher, Competition competition) {
        double score = 0.0;
        List<String> reasons = new java.util.ArrayList<>();

        Set<String> teacherDomains = recommendationService.getUserReviewDomainNames(teacher.getProfile()).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        Set<String> teacherCapabilities = recommendationService.getUserCapabilityNames(teacher.getProfile()).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        Set<String> competitionDomains = recommendationService.getCompetitionDomainNames(competition).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        Set<String> competitionCapabilities = recommendationService.getCompetitionCapabilityNames(competition).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());

        for (String domain : competitionDomains) {
            if (teacherDomains.contains(domain)) {
                score += 3.0;
                reasons.add("领域直连: " + domain);
            }
            Set<String> relatedCapabilities = recommendationService.getDomainToSkillMap().getOrDefault(domain, Set.of());
            List<String> matchedCapabilities = teacherCapabilities.stream()
                    .filter(relatedCapabilities::contains)
                    .sorted()
                    .toList();
            if (!matchedCapabilities.isEmpty()) {
                score += 1.5 + Math.min(1.0, matchedCapabilities.size() * 0.25);
                reasons.add("能力支撑: " + String.join(", ", matchedCapabilities));
            }
        }

        long directCapabilityHits = teacherCapabilities.stream().filter(competitionCapabilities::contains).count();
        if (directCapabilityHits > 0) {
            score += directCapabilityHits * 1.2;
            reasons.add("直接命中能力标签 " + directCapabilityHits + " 项");
        }
        return new MatchResult(score, String.join("; ", reasons));
    }

    private MatchResult calculateCompetitionMatch(Competition comp, User expert) {
        double score = 0.0;
        List<String> reasons = new java.util.ArrayList<>();

        Set<String> compDomains = recommendationService.getCompetitionDomainNames(comp).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        Set<String> compCapabilities = recommendationService.getCompetitionCapabilityNames(comp).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        if (compDomains.isEmpty() && compCapabilities.isEmpty())
            return new MatchResult(0.0, "");

        Set<String> expertDomains = recommendationService.getUserReviewDomainNames(expert.getProfile()).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());
        Set<String> expertCapabilities = recommendationService.getUserCapabilityNames(expert.getProfile()).stream()
                .map(recommendationService::normalizeTag)
                .collect(Collectors.toSet());

        for (String compDomain : compDomains) {
            if (expertDomains.contains(compDomain)) {
                score += 3.0;
                reasons.add("领域匹配: " + compDomain);
            }
            Set<String> relatedCapabilities = recommendationService.getDomainToSkillMap().getOrDefault(compDomain, Set.of());
            List<String> matchedCapabilities = expertCapabilities.stream()
                    .filter(relatedCapabilities::contains)
                    .sorted()
                    .toList();
            if (!matchedCapabilities.isEmpty()) {
                score += 1.5 + Math.min(1.0, matchedCapabilities.size() * 0.25);
                reasons.add("能力匹配: " + String.join(", ", matchedCapabilities));
            }
        }

        long directCapabilityHits = expertCapabilities.stream().filter(compCapabilities::contains).count();
        if (directCapabilityHits > 0) {
            score += directCapabilityHits * 1.2;
            reasons.add("直接命中能力标签 " + directCapabilityHits + " 项");
        }
        return new MatchResult(score, String.join("; ", reasons));
    }

    private UserPublicProfileResponse mapToUserPublicProfileResponse(User user) {
        UserPublicProfileResponse response = new UserPublicProfileResponse();
        response.setUid(user.getUid());
        response.setAvatar(user.getAvatar());
        response.setEmail(user.getEmail());
        response.setRoles(user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toList()));
        response.setLastLoginTime(user.getLastLoginTime());

        if (user.getProfile() != null) {
            response.setRealName(user.getProfile().getRealName());
            response.setNickname(UserNameUtils.resolveDisplayName(
                    user.getProfile().getRealName(),
                    user.getNickname(),
                    user.getUid(),
                    response.getRoles()));
            response.setIntroduction(user.getProfile().getIntroduction());
            response.setMajor(user.getProfile().getMajor());
            response.setTitle(user.getProfile().getTitle());
            response.setCollege(user.getProfile().getCollege());
            response.setGrade(user.getProfile().getGrade());
            
            response.setSkillTags(user.getProfile().getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName()).collect(Collectors.toList()));
            response.setExpertTags(
                    user.getProfile().getUserExpertTags().stream().map(ut -> ut.getExpertTag().getName()).collect(Collectors.toList()));
            response.setAwardsHistory(user.getProfile().getAwards().stream().map(UserAward::getAwardName).collect(Collectors.toList()));
            
            recommendationService.populateSkillProfile(
                user.getUid(),
                user.getProfile(),
                response::setSkillLevels,
                response::setSkillXP,
                response::setEndorsements,
                response::setVerifiedTags,
                response::setRecommendedTags
            );

            response.setTagProfile(unifiedTagService.getUserTagProfile(user.getUid()));
            if ((response.getSkillTags() == null || response.getSkillTags().isEmpty()) && response.getTagProfile() != null) {
                response.setSkillTags(response.getTagProfile().getSelectedCapabilities().stream().map(TagLiteDto::getName).collect(Collectors.toList()));
            }
            if ((response.getExpertTags() == null || response.getExpertTags().isEmpty()) && response.getTagProfile() != null) {
                response.setExpertTags(response.getTagProfile().getReviewDomains().stream().map(TagLiteDto::getName).collect(Collectors.toList()));
            }
        }

        if (response.getNickname() == null) {
            response.setNickname(UserNameUtils.resolveDisplayName(null, user.getNickname(), user.getUid(), response.getRoles()));
        }

        return response;
    }
}
