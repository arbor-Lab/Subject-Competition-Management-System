package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.stats.PredictionResponse;
import com.example.subject_competition_management_system.dto.stats.StatsChartResponse;
import com.example.subject_competition_management_system.dto.stats.StatsOverviewResponse;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class StatisticsService {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CompetitionRepository competitionRepository;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private WorkRepository workRepository;
    @Autowired
    private UserProfileRepository userProfileRepository;
    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Transactional(readOnly = true)
    public StatsOverviewResponse getOverview() {
        long users = userRepository.count();
        long competitions = competitionRepository.count();
        long teams = teamRepository.count();
        long works = workRepository.count();
        return new StatsOverviewResponse(users, competitions, teams, works);
    }

    @Transactional(readOnly = true)
    public PredictionResponse getPrediction() {
        List<Team> winningTeams = teamRepository.findAllWinningTeams();
        if (winningTeams.isEmpty()) {
            return new PredictionResponse();
        }

        double totalTeams = winningTeams.size();
        long teamsWithSenior = 0;
        long totalSkills = 0;
        long totalMembers = 0;
        long crossMajorTeams = 0;

        for (Team team : winningTeams) {
            List<TeamMember> members = teamMemberRepository.findByTeamId(team.getId());
            totalMembers += members.size();
            
            Set<String> majors = new HashSet<>();
            boolean hasSenior = false;
            
            for (TeamMember member : members) {
                Optional<UserProfile> profileOpt = userProfileRepository.findById(Objects.requireNonNull(member.getUser().getUid()));
                if (profileOpt.isPresent()) {
                    UserProfile profile = profileOpt.get();
                    if (profile.getGrade() != null && (profile.getGrade().contains("4") || profile.getGrade().toLowerCase().contains("senior"))) {
                        hasSenior = true;
                    }
                    if (profile.getUserExpertTags() != null) {
                        totalSkills += profile.getUserExpertTags().size();
                    }
                    if (profile.getMajor() != null) {
                        majors.add(profile.getMajor());
                    }
                }
            }
            
            if (hasSenior) teamsWithSenior++;
            if (majors.size() > 1) crossMajorTeams++;
        }

        PredictionResponse response = new PredictionResponse();
        response.setSeniorPresenceRate(teamsWithSenior / totalTeams);
        response.setAvgSkillCount(totalSkills / totalMembers);
        response.setAvgTeamSize(totalMembers / totalTeams);
        response.setCrossMajorRate(crossMajorTeams / totalTeams);
        response.setWinningTeamSampleSize(winningTeams.size());

        Map<String, Double> factors = new LinkedHashMap<>();
        factors.put("Team Experience (Senior)", 0.35);
        factors.put("Skill Diversity", 0.30);
        factors.put("Cross-Major Collaboration", 0.25);
        factors.put("Team Size Stability", 0.10);
        response.setSuccessFactors(factors);

        return response;
    }

    @Transactional(readOnly = true)
    public StatsChartResponse getCharts() {
        StatsChartResponse response = new StatsChartResponse();

        // Competition Trend
        List<Object[]> trendData = competitionRepository.findMonthlyTrend();
        Map<String, Long> trendMap = new TreeMap<>(); // Sorted
        for (Object[] row : trendData) {
            String month = (String) row[0];
            if (month == null) {
                continue;
            }
            Long count = ((Number) row[1]).longValue();
            trendMap.put(month, count);
        }
        response.setCompetitionTrend(trendMap);

        // College Distribution
        List<Object[]> collegeData = userProfileRepository.findCollegeDistribution();
        Map<String, Long> collegeMap = new LinkedHashMap<>();
        for (Object[] row : collegeData) {
            String college = (String) row[0];
            Long count = ((Number) row[1]).longValue();
            collegeMap.put(college, count);
        }
        response.setCollegeDistribution(collegeMap);

        // Award Distribution
        List<Object[]> awardData = teamRepository.findAwardDistribution();
        Map<String, Long> awardMap = new LinkedHashMap<>();
        for (Object[] row : awardData) {
            String award = (String) row[0];
            Long count = ((Number) row[1]).longValue();
            awardMap.put(award, count);
        }
        response.setAwardDistribution(awardMap);

        // Cross Major Analysis
        List<Object[]> majorData = teamRepository.findTeamMemberMajors();
        Map<Long, Set<String>> teamMajorsMap = new HashMap<>();
        for (Object[] row : majorData) {
            Long teamId = (Long) row[0];
            String major = (String) row[1];
            if (major != null) {
                teamMajorsMap.computeIfAbsent(teamId, k -> new TreeSet<>()).add(major);
            }
        }

        Map<String, Long> comboMap = new LinkedHashMap<>();
        for (Set<String> majors : teamMajorsMap.values()) {
            if (majors.size() > 1) {
                String combo = String.join(" + ", majors);
                comboMap.put(combo, comboMap.getOrDefault(combo, 0L) + 1);
            }
        }
        
        // Sort combo map by count descending
        Map<String, Long> sortedComboMap = comboMap.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));
        response.setCrossMajorAnalysis(sortedComboMap);

        return response;
    }
}
