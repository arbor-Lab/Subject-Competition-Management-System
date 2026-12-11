package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.competition.CompetitionRequest;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.review.ReviewTemplateDto;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.exception.ResourceNotFoundException;
import com.example.subject_competition_management_system.repository.*;
import com.example.subject_competition_management_system.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.lang.NonNull;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.time.LocalDateTime;
import java.time.LocalDate;

@Service
@Transactional
public class CompetitionService {
    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private CompetitionReservationRepository reservationRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ReviewTemplateService reviewTemplateService;

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private RecommendationService recommendationService;

    @Transactional
    @Caching(evict = {
        @CacheEvict(value = "competitions", allEntries = true),
        @CacheEvict(value = "activeCompetitions", allEntries = true),
        @CacheEvict(value = "recCompetitions", allEntries = true)
    })
    public CompetitionResponse createCompetition(CompetitionRequest request, String userId) {
        Competition competition = new Competition();
        competition.setTitle(request.getTitle());
        competition.setCoverUrl(request.getCoverUrl());
        competition.setType(request.getType());
        competition.setLevel(request.getLevel());
        competition.setHostUnit(request.getHostUnit());
        competition.setDescription(request.getDescription());
        competition.setRules(request.getRules());
        competition.setMinTeamMembers(request.getMinTeamMembers() != null ? request.getMinTeamMembers() : 1);
        competition.setMaxParticipants(request.getMaxParticipants() != null ? request.getMaxParticipants() : 5);
        competition.setStatus(Competition.STATUS_PUBLISHED); // 初始为已发布
        competition.setCreatedBy(userId);

        // Map scoring params
        if (request.getScoringParams() != null) {
            for (Map<String, Object> param : request.getScoringParams()) {
                CompetitionScoringItem item = new CompetitionScoringItem();
                item.setCompetition(competition);
                item.setName((String) param.get("name"));
                Object weightObj = param.get("weight");
                item.setWeight(weightObj instanceof Number ? ((Number) weightObj).doubleValue() : 0.0);
                item.setDescription((String) param.get("description"));
                competition.getScoringItems().add(item);
            }
        }

        // Map award params
        if (request.getAwardParams() != null) {
            for (Map<String, Object> param : request.getAwardParams()) {
                CompetitionAward award = new CompetitionAward();
                award.setCompetition(competition);
                award.setName((String) param.get("name"));
                Object countObj = param.get("count");
                award.setCount(countObj instanceof Number ? ((Number) countObj).intValue() : 0);
                award.setDescription((String) param.get("description"));
                competition.getAwards().add(award);
            }
        }

        // Handle Department
        if (SecurityUtils.isDeptAdmin()) {
            Long deptId = SecurityUtils.getCurrentUserDepartmentId();
            if (deptId != null) {
                departmentRepository.findById(deptId).ifPresent(competition::setDepartment);
            }
        } else if (SecurityUtils.isSuperAdmin() && request.getDepartmentId() != null) {
            departmentRepository.findById(Objects.requireNonNull(request.getDepartmentId())).ifPresent(competition::setDepartment);
        }

        // Handle legacy expert tags
        if (request.getExpertTagIds() != null && !request.getExpertTagIds().isEmpty()) {
            Set<ExpertTag> tags = new HashSet<>(expertTagRepository.findAllById(Objects.requireNonNull(request.getExpertTagIds())));
            competition.setExpertTags(tags);
        }

        if (request.getDomainIds() != null) {
            List<Tag> domains = tagRepository.findByIdIn(request.getDomainIds()).stream()
                    .filter(tag -> Tag.TYPE_DOMAIN.equals(tag.getTagType()))
                    .filter(tag -> Tag.STATUS_ACTIVE.equals(tag.getStatus()))
                    .collect(Collectors.toList());
            competition.setDomainTags(new LinkedHashSet<>(domains));
        }
        
        LocalDateTime regStart = LocalDateTime.parse(request.getRegStartTime());
        LocalDateTime regEnd = LocalDateTime.parse(request.getRegEndTime());
        LocalDateTime compStart = LocalDateTime.parse(request.getCompStartTime());
        LocalDateTime compEnd = LocalDateTime.parse(request.getCompEndTime());
        LocalDateTime reviewStart = LocalDateTime.parse(request.getReviewStartTime());
        LocalDateTime reviewEnd = LocalDateTime.parse(request.getReviewEndTime());
        LocalDateTime conclusion = LocalDateTime.parse(request.getConclusionTime());

        validateCompetitionTimes(regStart, regEnd, compStart, compEnd, reviewStart, reviewEnd, conclusion);

        competition.setRegStartTime(regStart);
        competition.setRegEndTime(regEnd);
        competition.setCompStartTime(compStart);
        competition.setCompEndTime(compEnd);
        competition.setReviewStartTime(reviewStart);
        competition.setReviewEndTime(reviewEnd);
        competition.setConclusionTime(conclusion);

        Competition savedCompetition = competitionRepository.save(competition);

        // Automatically create a ReviewTemplate based on scoringParams if present
        if (request.getScoringParams() != null && !request.getScoringParams().isEmpty()) {
            ReviewTemplateDto templateDto = new ReviewTemplateDto();
            templateDto.setCompetitionId(savedCompetition.getId());
            templateDto.setTitle(savedCompetition.getTitle() + " 评审模板");
            
            List<ReviewTemplateDto.Criterion> criteria = new ArrayList<>();
            for (Map<String, Object> param : request.getScoringParams()) {
                ReviewTemplateDto.Criterion criterion = new ReviewTemplateDto.Criterion();
                String name = (String) param.get("name");
                criterion.setKey(name.toLowerCase().replaceAll("\\s+", "_"));
                criterion.setLabel(name);
                criterion.setMaxScore(100.0); // Default max score
                
                Object weightObj = param.get("weight");
                if (weightObj instanceof Number) {
                    criterion.setWeight(((Number) weightObj).doubleValue());
                }
                
                criterion.setType("SCORE");
                criteria.add(criterion);
            }
            templateDto.setCriteria(criteria);
            reviewTemplateService.createOrUpdateTemplate(templateDto);
        }

        return mapToResponse(savedCompetition);
    }

    private void validateCompetitionTimes(LocalDateTime regStart, LocalDateTime regEnd, LocalDateTime compStart, LocalDateTime compEnd, 
                                        LocalDateTime reviewStart, LocalDateTime reviewEnd, LocalDateTime conclusion) {
        if (regStart.isAfter(regEnd)) {
            throw new IllegalArgumentException("报名开始时间必须早于结束时间");
        }
        if (compStart.isAfter(compEnd)) {
            throw new IllegalArgumentException("比赛开始时间必须早于结束时间");
        }
        if (regStart.isAfter(compEnd)) {
            throw new IllegalArgumentException("报名开始时间必须早于比赛结束时间");
        }
        if (reviewStart.isAfter(reviewEnd)) {
            throw new IllegalArgumentException("评审开始时间必须早于结束时间");
        }
        if (reviewEnd.isAfter(conclusion)) {
            throw new IllegalArgumentException("结果公示时间必须早于竞赛结项时间");
        }
        if (compEnd.isAfter(reviewStart)) {
            throw new IllegalArgumentException("评审必须在竞赛结束后开始");
        }
    }
@Transactional
    @Caching(evict = {
        @CacheEvict(value = "competitions", allEntries = true),
        @CacheEvict(value = "activeCompetitions", allEntries = true),
        @CacheEvict(value = "recCompetitions", allEntries = true)
    })
    public void updateCompetition(Long id, CompetitionRequest request) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在"));

        // Permission check for Dept Admin
        if (SecurityUtils.isDeptAdmin()) {
            Long userDeptId = SecurityUtils.getCurrentUserDepartmentId();
            if (competition.getDepartment() == null || !competition.getDepartment().getId().equals(userDeptId)) {
                throw new RuntimeException("无权修改其他学院的竞赛");
            }
        }

        competition.setTitle(request.getTitle());
        competition.setCoverUrl(request.getCoverUrl());
        competition.setType(request.getType());
        competition.setLevel(request.getLevel());
        competition.setHostUnit(request.getHostUnit());
        competition.setDescription(request.getDescription());
        competition.setRules(request.getRules());
        competition.setMinTeamMembers(request.getMinTeamMembers() != null ? request.getMinTeamMembers() : 1);
        competition.setMaxParticipants(request.getMaxParticipants() != null ? request.getMaxParticipants() : 5);

        // Update scoring params
        competition.getScoringItems().clear();
        if (request.getScoringParams() != null) {
            for (Map<String, Object> param : request.getScoringParams()) {
                CompetitionScoringItem item = new CompetitionScoringItem();
                item.setCompetition(competition);
                item.setName((String) param.get("name"));
                Object weightObj = param.get("weight");
                item.setWeight(weightObj instanceof Number ? ((Number) weightObj).doubleValue() : 0.0);
                item.setDescription((String) param.get("description"));
                competition.getScoringItems().add(item);
            }
        }

        // Update award params
        competition.getAwards().clear();
        if (request.getAwardParams() != null) {
            for (Map<String, Object> param : request.getAwardParams()) {
                CompetitionAward award = new CompetitionAward();
                award.setCompetition(competition);
                award.setName((String) param.get("name"));
                Object countObj = param.get("count");
                award.setCount(countObj instanceof Number ? ((Number) countObj).intValue() : 0);
                award.setDescription((String) param.get("description"));
                competition.getAwards().add(award);
            }
        }

        // Update legacy expert tags
        if (request.getExpertTagIds() != null) {
            Set<ExpertTag> tags = new HashSet<>(expertTagRepository.findAllById(Objects.requireNonNull(request.getExpertTagIds())));
            competition.setExpertTags(tags);
        }

        if (request.getDomainIds() != null) {
            List<Tag> domains = tagRepository.findByIdIn(request.getDomainIds()).stream()
                    .filter(tag -> Tag.TYPE_DOMAIN.equals(tag.getTagType()))
                    .filter(tag -> Tag.STATUS_ACTIVE.equals(tag.getStatus()))
                    .collect(Collectors.toList());
            competition.setDomainTags(new LinkedHashSet<>(domains));
        }

        LocalDateTime regStart = LocalDateTime.parse(request.getRegStartTime());
        LocalDateTime regEnd = LocalDateTime.parse(request.getRegEndTime());
        LocalDateTime compStart = LocalDateTime.parse(request.getCompStartTime());
        LocalDateTime compEnd = LocalDateTime.parse(request.getCompEndTime());
        LocalDateTime reviewStart = LocalDateTime.parse(request.getReviewStartTime());
        LocalDateTime reviewEnd = LocalDateTime.parse(request.getReviewEndTime());
        LocalDateTime conclusion = LocalDateTime.parse(request.getConclusionTime());

        validateCompetitionTimes(regStart, regEnd, compStart, compEnd, reviewStart, reviewEnd, conclusion);

        competition.setRegStartTime(regStart);
        competition.setRegEndTime(regEnd);
        competition.setCompStartTime(compStart);
        competition.setCompEndTime(compEnd);
        competition.setReviewStartTime(reviewStart);
        competition.setReviewEndTime(reviewEnd);
        competition.setConclusionTime(conclusion);

        Competition savedCompetition = competitionRepository.save(competition);

        // Sync ReviewTemplate if scoringParams changed
        if (request.getScoringParams() != null && !request.getScoringParams().isEmpty()) {
            ReviewTemplateDto templateDto = new ReviewTemplateDto();
            templateDto.setCompetitionId(savedCompetition.getId());
            templateDto.setTitle(savedCompetition.getTitle() + " 评审模板");
            
            List<ReviewTemplateDto.Criterion> criteria = new ArrayList<>();
            for (Map<String, Object> param : request.getScoringParams()) {
                ReviewTemplateDto.Criterion criterion = new ReviewTemplateDto.Criterion();
                String name = (String) param.get("name");
                criterion.setKey(name.toLowerCase().replaceAll("\\s+", "_"));
                criterion.setLabel(name);
                criterion.setMaxScore(100.0);
                
                Object weightObj = param.get("weight");
                if (weightObj instanceof Number) {
                    criterion.setWeight(((Number) weightObj).doubleValue());
                }
                
                criterion.setType("SCORE");
                criteria.add(criterion);
            }
            templateDto.setCriteria(criteria);
            reviewTemplateService.createOrUpdateTemplate(templateDto);
        }
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(value = "competitions", allEntries = true),
        @CacheEvict(value = "activeCompetitions", allEntries = true),
        @CacheEvict(value = "recCompetitions", allEntries = true)
    })
    public void autoScoreCompetition(Long id) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在"));
        
        // 调用 ReviewService 执行评分逻辑
        reviewService.autoScoreRemainingWorks(competition);
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(value = "competitions", allEntries = true),
        @CacheEvict(value = "activeCompetitions", allEntries = true),
        @CacheEvict(value = "recCompetitions", allEntries = true)
    })
    public void deleteCompetition(Long id) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在"));

        // Permission check for Dept Admin
        if (SecurityUtils.isDeptAdmin()) {
            Long userDeptId = SecurityUtils.getCurrentUserDepartmentId();
            if (competition.getDepartment() == null || !competition.getDepartment().getId().equals(userDeptId)) {
                throw new RuntimeException("无权删除其他学院的竞赛");
            }
        }

        competitionRepository.deleteById(Objects.requireNonNull(id));
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "competitions", key = "#keyword + '-' + #status + '-' + #pageable.pageNumber + '-' + #pageable.pageSize", unless = "#result == null")
    public Page<CompetitionResponse> getAllCompetitions(String keyword, String status, @NonNull Pageable pageable) {
        Long deptId = SecurityUtils.isDeptAdmin() ? SecurityUtils.getCurrentUserDepartmentId() : null;
        
        // Normalize empty strings to null for repository query
        String normalizedKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        String normalizedStatus = (status != null && !status.trim().isEmpty()) ? status.trim() : null;
        
        // Always use unpaged Pageable if we want the @Query's ORDER BY to be the primary sort
        Pageable finalPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        
        return competitionRepository.search(normalizedKeyword, normalizedStatus, deptId, finalPageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "activeCompetitions", key = "T(com.example.subject_competition_management_system.security.SecurityUtils).isDeptAdmin() ? T(com.example.subject_competition_management_system.security.SecurityUtils).getCurrentUserDepartmentId() : 'global'")
    public List<CompetitionResponse> getActiveCompetitions() {
        Long deptId = SecurityUtils.isDeptAdmin() ? SecurityUtils.getCurrentUserDepartmentId() : null;
        return competitionRepository.findActiveCompetitions(deptId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CompetitionResponse getCompetitionById(Long id) {
        return competitionRepository.findById(Objects.requireNonNull(id))
                .map(this::mapToResponse)
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在 (ID: " + id + ")"));
    }

    @Transactional
    public void reserveCompetition(Long competitionId, String userId) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(competitionId))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在 (ID: " + competitionId + ")"));
        User user = userRepository.findByUid(userId)
                .orElseThrow(() -> new ResourceNotFoundException("用户不存在"));

        if (reservationRepository.findByCompetitionIdAndUserUid(competitionId, userId).isPresent()) {
            throw new RuntimeException("您已预约过该竞赛");
        }

        CompetitionReservation reservation = new CompetitionReservation();
        reservation.setCompetition(competition);
        reservation.setUser(user);
        reservationRepository.save(reservation);
    }

    @Transactional
    public void cancelReservation(Long competitionId, String userId) {
        CompetitionReservation reservation = reservationRepository.findByCompetitionIdAndUserUid(competitionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("预约记录不存在"));
        reservationRepository.delete(reservation);
    }

    @Transactional(readOnly = true)
    public List<Long> getMyReservedCompetitionIds(String userId) {
        return reservationRepository.findByUserUidOrderByCreateTimeDesc(userId).stream()
                .map(r -> Objects.requireNonNull(r.getCompetition().getId()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CompetitionResponse> getMyReservedCompetitions(String userId) {
        return reservationRepository.findByUserUidOrderByCreateTimeDesc(userId).stream()
                .map(CompetitionReservation::getCompetition)
                .filter(Objects::nonNull)
                .distinct()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    // --- Status Transition Methods ---

    @Transactional
    @Caching(evict = {
        @CacheEvict(value = "competitions", allEntries = true),
        @CacheEvict(value = "activeCompetitions", allEntries = true),
        @CacheEvict(value = "recCompetitions", allEntries = true)
    })
    public void announceResults(Long id) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在"));
        
        if (!Competition.STATUS_REVIEWING.equals(competition.getStatus())) {
            throw new RuntimeException("只有评审中的竞赛可以公示结果");
        }
        
        // 自动评分并分配奖项
        reviewService.autoScoreRemainingWorks(competition);
        autoAssignAwards(competition);
        
        competition.setStatus(Competition.STATUS_RESULT_ANNOUNCED);
        competitionRepository.save(competition);
    }
    @Transactional
    public void autoAssignAwards(@NonNull Competition competition) {
        // 1. 获取竞赛的所有有效队伍
        List<Team> teams = teamRepository.findByCompetitionId(Objects.requireNonNull(competition.getId()));
        List<Team> eligibleTeams = teams.stream()
                .filter(t -> Team.STATUS_REGISTERED.equals(t.getStatus()) || 
                            Team.STATUS_COMPETING.equals(t.getStatus()) || 
                            Team.STATUS_ENDED.equals(t.getStatus()))
                .collect(Collectors.toList());

        // 2. 获取每个队伍的成绩
        Map<Long, Double> teamScores = new HashMap<>();
        for (Team team : eligibleTeams) {
            workRepository.findByTeamId(Objects.requireNonNull(team.getId())).ifPresent(work -> {
                if (work.getScore() != null) {
                    teamScores.put(team.getId(), work.getScore());
                }
            });
        }

        // 3. 按照成绩从高到低排序，没有成绩的排在最后
        eligibleTeams.sort((t1, t2) -> {
            Double s1 = teamScores.getOrDefault(t1.getId(), -1.0);
            Double s2 = teamScores.getOrDefault(t2.getId(), -1.0);
            return s2.compareTo(s1);
        });

        // 4. 获取奖项参数并按优先级排序
        List<CompetitionAward> awards = new ArrayList<>(competition.getAwards());
        // Simple sort by name or id if priority is not available in new entity
        awards.sort(Comparator.comparing(CompetitionAward::getName));

        // 5. 顺序分配奖项
        int teamIdx = 0;
        for (CompetitionAward award : awards) {
            String awardName = award.getName();
            int count = award.getCount();
            
            for (int i = 0; i < count && teamIdx < eligibleTeams.size(); i++) {
                Team team = eligibleTeams.get(teamIdx++);
                if (teamScores.containsKey(team.getId())) {
                    team.setAward(awardName);
                    
                    // 获奖后，为所有队员发放技能 XP
                    int awardXP = recommendationService.calculateAwardXP(competition, awardName, LocalDateTime.now());
                    if (competition.getExpertTags() != null) {
                        List<String> tagNames = competition.getExpertTags().stream().map(ExpertTag::getName).collect(Collectors.toList());
                        for (TeamMember member : teamMemberRepository.findByTeamId(Objects.requireNonNull(team.getId()))) {
                            recommendationService.grantSkillXP(member.getUser().getUid(), tagNames, awardXP);
                        }
                    }
                } else {
                    team.setAward(null);
                }
                teamRepository.save(team);
            }
        }
        
        // 6. 清除其余队伍的奖项
        while (teamIdx < eligibleTeams.size()) {
            Team team = eligibleTeams.get(teamIdx++);
            team.setAward(null);
            teamRepository.save(team);
        }
    }

    private int getInt(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }

    @Transactional
    public void cancelCompetition(Long id) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在"));
        
        List<String> cancellableStatuses = Arrays.asList(
            Competition.STATUS_PUBLISHED,
            Competition.STATUS_REGISTRATION
        );
        
        if (!cancellableStatuses.contains(competition.getStatus())) {
            throw new RuntimeException("当前状态下无法取消竞赛");
        }
        
        competition.setStatus(Competition.STATUS_CANCELLED);
        competitionRepository.save(competition);
    }

    @Transactional
    public void startReview(Long id) {
        Competition competition = competitionRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在"));
        
        if (!Competition.STATUS_ONGOING.equals(competition.getStatus()) && !Competition.STATUS_PUBLISHED.equals(competition.getStatus())) {
            throw new RuntimeException("只有进行中或已发布的竞赛可以手动开始评审");
        }
        
        competition.setStatus(Competition.STATUS_REVIEWING);
        competitionRepository.save(competition);
    }

    // Update competition status based on time
    @Scheduled(fixedDelay = 60000) // 每分钟检查一次
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = "competitions", allEntries = true),
        @CacheEvict(value = "activeCompetitions", allEntries = true),
        @CacheEvict(value = "recCompetitions", allEntries = true)
    })
    public void updateCompetitionStatuses() {
        List<Competition> competitions = competitionRepository.findAll();
        LocalDateTime now = LocalDateTime.now();

        for (Competition c : competitions) {
            String oldStatus = c.getStatus();
            String newStatus = oldStatus;

            // 仅对已发布及之后的状态进行自动流转
            if (isStatusAfterPublished(oldStatus)) {
                if (c.getRegStartTime() != null && c.getRegEndTime() != null && 
                    c.getCompStartTime() != null && c.getCompEndTime() != null) {
                    
                    if (now.isBefore(c.getRegStartTime())) {
                        newStatus = Competition.STATUS_PUBLISHED;
                    } else if (now.isAfter(c.getRegStartTime()) && now.isBefore(c.getRegEndTime())) {
                        newStatus = Competition.STATUS_REGISTRATION;
                    } else if (now.isAfter(c.getRegEndTime()) && now.isBefore(c.getCompStartTime())) {
                        newStatus = Competition.STATUS_PREPARING; 
                    } else if (now.isAfter(c.getCompStartTime()) && now.isBefore(c.getCompEndTime())) {
                        newStatus = Competition.STATUS_ONGOING;
                    } else if (now.isAfter(c.getReviewStartTime()) && now.isBefore(c.getReviewEndTime())) {
                        newStatus = Competition.STATUS_REVIEWING;
                    } else if (now.isAfter(c.getReviewEndTime()) && now.isBefore(c.getConclusionTime())) {
                        newStatus = Competition.STATUS_RESULT_ANNOUNCED;
                    } else if (now.isAfter(c.getConclusionTime())) {
                        newStatus = Competition.STATUS_ENDED;
                    }
                }
            }

            // 仅当状态改变且新状态在流转链条中更靠后时更新
            if (!newStatus.equals(oldStatus) && !isFinalStatus(oldStatus)) {
                if (getStatusPriority(newStatus) > getStatusPriority(oldStatus)) {
                        c.setStatus(newStatus);
                        
                        // 如果状态变为结果公示，自动评分并分配奖项
                        if (Competition.STATUS_RESULT_ANNOUNCED.equals(newStatus)) {
                            reviewService.autoScoreRemainingWorks(c);
                            autoAssignAwards(c);
                        }

                        competitionRepository.save(c);

                    // 如果竞赛开始（ONGOING及之后），清理不再需要的状态或通知
                    if (getStatusPriority(newStatus) >= getStatusPriority(Competition.STATUS_ONGOING)) {
                        // 此处原本有清理 REJECTED 队伍的逻辑，由于审批功能已取消，现已移除
                    }

                    // 如果状态变为报名开始，通知已预约用户
                    if (Competition.STATUS_REGISTRATION.equals(newStatus)) {
                        List<CompetitionReservation> reservations = reservationRepository.findByCompetitionId(c.getId());
                        for (CompetitionReservation reservation : reservations) {
                            notificationService.sendNotification(
                                reservation.getUser().getUid(),
                                "COMPETITION_START",
                                "报名已开始",
                                "您预约的竞赛 '" + c.getTitle() + "' 现已开始报名，请及时前往报名！",
                                c.getId()
                            );
                        }
                    }
                }
            }
        }
    }

    private int getStatusPriority(String status) {
        switch (status) {
            case Competition.STATUS_PUBLISHED: return 2;
            case Competition.STATUS_REGISTRATION: return 3;
            case Competition.STATUS_PREPARING: return 4;
            case Competition.STATUS_ONGOING: return 5;
            case Competition.STATUS_REVIEWING: return 6;
            case Competition.STATUS_RESULT_ANNOUNCED: return 7;
            case Competition.STATUS_ENDED: return 8;
            case Competition.STATUS_CANCELLED: return -1;
            default: return 0;
        }
    }

    private boolean isStatusAfterPublished(String status) {
        List<String> afterPublished = Arrays.asList(
            Competition.STATUS_PUBLISHED, 
            Competition.STATUS_REGISTRATION, 
            Competition.STATUS_PREPARING,
            Competition.STATUS_ONGOING,
            Competition.STATUS_REVIEWING,
            Competition.STATUS_RESULT_ANNOUNCED,
            Competition.STATUS_ENDED
        );
        return afterPublished.contains(status);
    }

    private boolean isFinalStatus(String status) {
        return Competition.STATUS_CANCELLED.equals(status) || 
               Competition.STATUS_ENDED.equals(status);
    }

    // 发送已预约竞赛和即将开始竞赛的通知
    // @Scheduled(cron = "0 0 10 * * ?") // 每天上午10点
    @Transactional
    public void sendScheduledNotifications() {
        List<Competition> competitions = competitionRepository.findAll();
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        for (Competition c : competitions) {
            // 1. 通知明日开始报名
            if (c.getRegStartTime() != null && 
                c.getRegStartTime().toLocalDate().isEqual(tomorrow)) {
                
                // 通知预约的用户
                List<CompetitionReservation> reservations = reservationRepository.findByCompetitionId(c.getId());
                for (CompetitionReservation reservation : reservations) {
                    notificationService.sendNotification(
                        reservation.getUser().getUid(),
                        "COMPETITION_REMINDER",
                        "报名明日开始",
                        "竞赛 '" + c.getTitle() + "' 的报名将于明日开始！",
                        c.getId()
                    );
                }

                // 通知关注此赛事的队伍（处于组队中或待审核状态）
                List<Team> teams = teamRepository.findByCompetitionId(c.getId());
                for (Team team : teams) {
                    if (Team.STATUS_GATHERING.equals(team.getStatus()) || Team.STATUS_PENDING_APPROVAL.equals(team.getStatus())) {
                        List<TeamMember> members = teamMemberRepository.findByTeamId(team.getId());
                        for (TeamMember member : members) {
                             notificationService.sendNotification(
                                member.getUser().getUid(),
                                "COMPETITION_REMINDER",
                                "报名明日开始",
                                "竞赛 '" + c.getTitle() + "' 的报名将于明日开始！您的队伍 '" + team.getName() + "' 正在关注此赛事。",
                                c.getId()
                            );
                        }
                    }
                }
            }

            // 2. 通知明日开始比赛
            if (c.getCompStartTime() != null && 
                c.getCompStartTime().toLocalDate().isEqual(tomorrow)) {
                
                List<Team> teams = teamRepository.findByCompetitionId(c.getId());
                for (Team team : teams) {
                    // 假设 APPROVED 意味着成功报名/参赛
                    if (Team.STATUS_REGISTERED.equals(team.getStatus()) || Team.STATUS_COMPETING.equals(team.getStatus())) {
                        List<TeamMember> members = teamMemberRepository.findByTeamId(team.getId());
                        for (TeamMember member : members) {
                             notificationService.sendNotification(
                                member.getUser().getUid(),
                                "COMPETITION_REMINDER",
                                "比赛明日开始",
                                "竞赛 '" + c.getTitle() + "' 将于明日开始！祝 '" + team.getName() + "' 队好运。",
                                c.getId()
                            );
                        }
                    }
                }
            }
        }
    }


    @Transactional(readOnly = true)
    public List<CompetitionResponse> recommendCompetitions(String userId) {
        User user = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        UserProfile profile = user.getProfile();
        if (profile == null) {
            return Collections.emptyList();
        }
        
        // 获取用户的所有能力标签名称（大小写统一）
        Set<String> userCapabilities = recommendationService.getUserCapabilityNames(profile).stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
        
        // 补充从 awards 中提取的关键词
        if (profile.getAwards() != null) {
            for (UserAward award : profile.getAwards()) {
                if (award.getAwardName() != null) {
                    // 从奖项名称中提取可能有用的关键词
                    String awardName = award.getAwardName().toLowerCase();
                    // 尝试提取学科相关关键词
                    for (String keyword : new String[]{"数学", "物理", "化学", "编程", "算法", "设计", "英语",
                            "机器人", "人工智能", "数据", "网络", "安全", "前端", "后端", "建模"}) {
                        if (awardName.contains(keyword.toLowerCase())) {
                            userCapabilities.add(keyword.toLowerCase());
                        }
                    }
                }
            }
        }
        
        if (userCapabilities.isEmpty()) {
            return Collections.emptyList();
        }
        
        List<Competition> activeCompetitions = competitionRepository.findActiveCompetitions(null);
        List<CompetitionResponse> results = new ArrayList<>();
        
        for (Competition comp : activeCompetitions) {
            Set<String> compCapabilities = recommendationService.getCompetitionCapabilityNames(comp).stream()
                    .map(String::toLowerCase)
                    .collect(Collectors.toSet());
            Set<String> compDomains = recommendationService.getCompetitionDomainNames(comp).stream()
                    .map(String::toLowerCase)
                    .collect(Collectors.toSet());
            
            if (compCapabilities.isEmpty() && compDomains.isEmpty()) {
                continue;
            }
            
            double score = 0.0;
            List<String> reasons = new ArrayList<>();
            
            // 能力标签直接匹配
            Set<String> matchedCapabilities = new HashSet<>(userCapabilities);
            matchedCapabilities.retainAll(compCapabilities);
            if (!matchedCapabilities.isEmpty()) {
                score += matchedCapabilities.size() * 2.0;
                reasons.add("能力匹配: " + String.join(", ", matchedCapabilities));
            }
            
            // 领域匹配（通过标题/描述关键词）
            String compText = (comp.getTitle() != null ? comp.getTitle().toLowerCase() : "")
                    + " " + (comp.getDescription() != null ? comp.getDescription().toLowerCase() : "");
            Set<String> matchedDomainKeywords = userCapabilities.stream()
                    .filter(compText::contains)
                    .collect(Collectors.toSet());
            if (!matchedDomainKeywords.isEmpty()) {
                score += matchedDomainKeywords.size() * 1.0;
                reasons.add("内容匹配: " + String.join(", ", matchedDomainKeywords));
            }
            
            if (score > 0) {
                CompetitionResponse response = mapToResponse(comp);
                response.setMatchScore(Math.min(score / 10.0, 1.0));
                response.setMatchReason(String.join("; ", reasons));
                results.add(response);
            }
        }
        
        results.sort((a, b) -> Double.compare(b.getMatchScore(), a.getMatchScore()));
        return results.stream().limit(6).collect(Collectors.toList());
    }
    

    public CompetitionResponse mapToResponse(Competition competition) {
        if (competition == null) return null;
        CompetitionResponse response = new CompetitionResponse();
        response.setId(competition.getId());
        response.setTitle(competition.getTitle());
        response.setCoverUrl(competition.getCoverUrl());
        response.setType(competition.getType());
        response.setLevel(competition.getLevel());
        response.setHostUnit(competition.getHostUnit());
        response.setDescription(competition.getDescription());
        response.setRules(competition.getRules());
        // Lazy status calculation for display
        String effectiveStatus = competition.getStatus();
        LocalDateTime now = LocalDateTime.now();
        
        if (Competition.STATUS_PUBLISHED.equals(effectiveStatus) || 
            Competition.STATUS_REGISTRATION.equals(effectiveStatus) ||
            Competition.STATUS_PREPARING.equals(effectiveStatus)) {
            
            if (competition.getRegEndTime() != null && now.isAfter(competition.getRegEndTime())) {
                effectiveStatus = Competition.STATUS_PREPARING;
            } else if (competition.getRegStartTime() != null && now.isAfter(competition.getRegStartTime())) {
                effectiveStatus = Competition.STATUS_REGISTRATION;
            }
        }
        
        response.setStatus(effectiveStatus);
        response.setCreatedBy(competition.getCreatedBy());
        
        if (competition.getDepartment() != null) {
            try {
                response.setDepartmentId(competition.getDepartment().getId());
                response.setDepartmentName(competition.getDepartment().getName());
            } catch (Exception e) {
                // Handle potential LazyInitializationException
            }
        }
        
        response.setRegStartTime(competition.getRegStartTime());
        response.setRegEndTime(competition.getRegEndTime());
        response.setCompStartTime(competition.getCompStartTime());
        response.setCompEndTime(competition.getCompEndTime());
        response.setReviewStartTime(competition.getReviewStartTime());
        response.setReviewEndTime(competition.getReviewEndTime());
        response.setConclusionTime(competition.getConclusionTime());
        response.setCreateTime(competition.getCreateTime());
        response.setMaxParticipants(competition.getMaxParticipants());
        response.setMinTeamMembers(competition.getMinTeamMembers());

        // Map scoring items back to DTO maps for compatibility
        if (competition.getScoringItems() != null) {
            response.setScoringParams(competition.getScoringItems().stream().map(item -> {
                Map<String, Object> map = new HashMap<>();
                map.put("name", item.getName());
                map.put("weight", item.getWeight());
                map.put("description", item.getDescription());
                return map;
            }).collect(Collectors.toList()));
        }

        // Map awards back to DTO maps for compatibility
        if (competition.getAwards() != null) {
            response.setAwardParams(competition.getAwards().stream().map(award -> {
                Map<String, Object> map = new HashMap<>();
                map.put("name", award.getName());
                map.put("count", award.getCount());
                map.put("description", award.getDescription());
                return map;
            }).collect(Collectors.toList()));
        }

        if (competition.getDomainTags() != null && !competition.getDomainTags().isEmpty()) {
            List<TagLiteDto> domains = unifiedTagService.toLiteDtos(competition.getDomainTags());
            response.setDomains(domains);
            response.setTags(domains.stream().map(TagLiteDto::getName).collect(Collectors.toList()));
            response.setExpertTags(domains.stream().map(TagLiteDto::getName).collect(Collectors.toCollection(LinkedHashSet::new)));

            LinkedHashMap<Long, TagLiteDto> suggestedCapabilities = new LinkedHashMap<>();
            for (Tag domain : competition.getDomainTags()) {
                if (domain == null || domain.getCapabilityTags() == null) {
                    continue;
                }
                for (Tag capability : domain.getCapabilityTags()) {
                    if (capability == null || !Tag.STATUS_ACTIVE.equals(capability.getStatus())) {
                        continue;
                    }
                    TagLiteDto dto = unifiedTagService.toLiteDto(capability);
                    if (dto != null) {
                        suggestedCapabilities.putIfAbsent(dto.getId(), dto);
                    }
                }
            }
            response.setSuggestedCapabilities(new ArrayList<>(suggestedCapabilities.values()));
        }

        // Use legacy expert tags as fallback tags
        if (competition.getExpertTags() != null) {
            if (response.getTags() == null || response.getTags().isEmpty()) {
                response.setTags(competition.getExpertTags().stream().map(ExpertTag::getName).collect(Collectors.toList()));
            }
        }
        
        if (competition.getExpertTags() != null) {
            try {
                response.setExpertTags(competition.getExpertTags().stream()
                        .filter(java.util.Objects::nonNull)
                        .map(tag -> {
                            try {
                                return tag.getName();
                            } catch (Exception e) {
                                return null;
                            }
                        })
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toSet()));
            } catch (Exception e) {
                // Handle potential LazyInitializationException
            }
        }
        
        return response;
    }
}
