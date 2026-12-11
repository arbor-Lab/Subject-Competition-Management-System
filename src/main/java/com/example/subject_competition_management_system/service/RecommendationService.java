package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.ExpertTagCatalog;
import com.example.subject_competition_management_system.config.RedisConfig;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.admin.UserResponse;
import com.example.subject_competition_management_system.dto.recommendation.TeammateRecommendationResponse;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

@Service
@Transactional
public class RecommendationService {

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private TeamRecruitmentRepository recruitmentRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private UserExpertTagRepository userExpertTagRepository;

    @Autowired
    private UserAwardRepository userAwardRepository;

    @Autowired
    private PeerEndorsementRepository peerEndorsementRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private UserTagFactRepository userTagFactRepository;

    @Autowired
    private CompetitionAwardRepository competitionAwardRepository;

    // 缓存标签映射：Skill -> Set of ExpertTag Names
    private Map<String, Set<String>> skillToDomainMap = null;

    private synchronized Map<String, Set<String>> getSkillToDomainMap() {
        if (skillToDomainMap == null) {
            skillToDomainMap = new HashMap<>();
            List<Tag> domains = tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE);
            for (Tag domain : domains) {
                if (domain.getCapabilityTags() == null) {
                    continue;
                }
                for (Tag capability : domain.getCapabilityTags()) {
                    if (capability == null) {
                        continue;
                    }
                    skillToDomainMap.computeIfAbsent(normalizeTag(capability.getDisplayName()), key -> new HashSet<>())
                            .add(normalizeTag(domain.getDisplayName()));
                }
            }
            List<ExpertTag> expertTags = expertTagRepository.findAll();
            for (ExpertTag et : expertTags) {
                if (et.getRelatedTags() != null) {
                    for (ExpertTag related : et.getRelatedTags()) {
                        skillToDomainMap.computeIfAbsent(normalizeTag(related.getName()), k -> new HashSet<>())
                                .add(normalizeTag(et.getName()));
                    }
                }
            }
        }
        return skillToDomainMap;
    }

    private Map<String, Set<String>> domainToSkillMap = null;

    public synchronized Map<String, Set<String>> getDomainToSkillMap() {
        if (domainToSkillMap == null) {
            domainToSkillMap = new HashMap<>();
            List<Tag> domains = tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE);
            for (Tag domain : domains) {
                if (domain.getCapabilityTags() == null) {
                    continue;
                }
                domainToSkillMap.put(
                        normalizeTag(domain.getDisplayName()),
                        domain.getCapabilityTags().stream()
                                .filter(Objects::nonNull)
                                .map(Tag::getDisplayName)
                                .map(this::normalizeTag)
                                .collect(Collectors.toSet())
                );
            }
            List<ExpertTag> expertTags = expertTagRepository.findAll();
            for (ExpertTag et : expertTags) {
                if (et.getRelatedTags() != null) {
                    domainToSkillMap.put(
                            normalizeTag(et.getName()),
                            et.getRelatedTags().stream().map(ExpertTag::getName).map(this::normalizeTag).collect(Collectors.toSet())
                    );
                }
            }
        }
        return domainToSkillMap;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = RedisConfig.CACHE_REC_TEAMMATES, key = "#recruitmentId")
    public List<TeammateRecommendationResponse> getRecommendedTeammates(Long recruitmentId) {
        TeamRecruitment recruitment = recruitmentRepository.findById(Objects.requireNonNull(recruitmentId))
                .orElseThrow(() -> new RuntimeException("招募信息不存在"));

        Set<String> requiredTags = getRecruitmentCapabilityNames(recruitment);
        if (requiredTags == null || requiredTags.isEmpty()) {
            return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型
        }

        List<TeamMember> currentMembers = teamMemberRepository.findByTeamId(Objects.requireNonNull(recruitment.getTeam().getId()));
        Set<String> teamMemberIds = currentMembers.stream()
                .map(tm -> tm.getUser().getUid())
                .collect(Collectors.toSet());

        Set<String> teamSkills = new HashSet<>();
        if (!teamMemberIds.isEmpty()) {
            Map<String, Map<String, Integer>> memberXp = loadCapabilityXpByUser(teamMemberIds);
            for (String memberId : teamMemberIds) {
                teamSkills.addAll(memberXp.getOrDefault(memberId, Collections.emptyMap()).keySet());
            }
        }

        Map<String, Double> teamVector = new HashMap<>();
        Map<String, Set<String>> skillToDomain = getSkillToDomainMap();
        Map<String, Set<String>> domainToSkill = getDomainToSkillMap();

        for (String tag : requiredTags) {
            String nTag = normalizeTag(tag);
            double baseWeight = teamSkills.contains(nTag) ? 0.8 : 1.5;
            teamVector.put(nTag, baseWeight);

            Set<String> domains = skillToDomain.get(nTag);
            if (domains != null) {
                for (String domain : domains) {
                    teamVector.put(domain, teamVector.getOrDefault(domain, 0.0) + baseWeight * 0.5);
                }
            }

            Set<String> subSkills = domainToSkill.get(nTag);
            if (subSkills != null) {
                for (String skill : subSkills) {
                    teamVector.put(skill, teamVector.getOrDefault(skill, 0.0) + baseWeight * 0.8);
                }
            }
        }

        // 候选池在数据库侧按角色过滤，后续所有关联数据一次性批量加载，循环内不再查库。
        List<UserProfile> candidates = userProfileRepository.findByRoleCodeExcludingUserIds(
                ROLE_STUDENT, teamMemberIds.isEmpty() ? List.of("__none__") : teamMemberIds);
        if (candidates.isEmpty()) {
            return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型
        }
        List<String> candidateIds = candidates.stream().map(UserProfile::getUserId).toList();
        Map<String, User> users = loadUsersWithRoles(candidateIds);
        Map<String, Map<String, Integer>> xpByUser = loadCapabilityXpByUser(candidateIds);
        Map<String, List<TeamMember>> membershipsByUser = loadMembershipsByUser(candidateIds);
        Map<String, List<UserAward>> awardsByUser = loadAwardsByUser(candidateIds);
        Map<Long, List<CompetitionAward>> competitionAwards = loadCompetitionAwards(membershipsByUser.values());

        return candidates.stream()
                .filter(profile -> users.containsKey(profile.getUserId()))
                .map(profile -> {
                    Map<String, Integer> baseXp = xpByUser.getOrDefault(profile.getUserId(), Collections.emptyMap());
                    Map<String, Double> userVector = calculateCapabilityVector(profile, baseXp,
                            membershipsByUser.getOrDefault(profile.getUserId(), Collections.emptyList()),
                            awardsByUser.getOrDefault(profile.getUserId(), Collections.emptyList()),
                            competitionAwards);
                    double similarity = calculateCosineSimilarity(teamVector, userVector);

                    if (similarity <= 0) return null;

                    List<String> reasons = generateMatchReasons(requiredTags, userVector, profile);

                    boolean isGapFiller = false;
                    for (String reqTag : requiredTags) {
                        String nTag = normalizeTag(reqTag);
                        if (!teamSkills.contains(nTag) && userVector.containsKey(nTag)) {
                            reasons.add(0, "✨ 补位推荐：该同学拥有团队目前紧缺的 [" + reqTag + "] 技能");
                            isGapFiller = true;
                            break;
                        }
                    }

                    User user = users.get(profile.getUserId());
                    UserResponse userResponse = mapToUserResponse(user, profile, baseXp.keySet());

                    return new TeammateRecommendationResponse(userResponse, similarity * (isGapFiller ? 1.2 : 1.0) * 100, reasons);
                })
                .filter(Objects::nonNull)
                .sorted((r1, r2) -> Double.compare(r2.getMatchScore(), r1.getMatchScore()))
                .limit(10)
                .collect(Collectors.toList());
    }

    private static final String ROLE_STUDENT = "ROLE_STUDENT";
    private static final String ROLE_TEACHER = "ROLE_TEACHER";

    private Map<String, User> loadUsersWithRoles(Collection<String> uids) {
        if (uids == null || uids.isEmpty()) {
            return Collections.emptyMap();
        }
        return userRepository.findAllWithRolesByUidIn(uids).stream()
                .collect(Collectors.toMap(User::getUid, user -> user, (left, right) -> left));
    }

    /** 批量构造 userId -> (标签 -> XP)，合并规则与 getUserCapabilityXp 完全一致。 */
    private Map<String, Map<String, Integer>> loadCapabilityXpByUser(Collection<String> uids) {
        Map<String, Map<String, Integer>> result = new HashMap<>();
        if (uids == null || uids.isEmpty()) {
            return result;
        }
        for (UserExpertTag ut : userExpertTagRepository.findByUserIdInWithExpertTag(uids)) {
            if (ut.getExpertTag() == null) {
                continue;
            }
            String tag = normalizeTag(ut.getExpertTag().getName());
            int xp = ut.getXp() != null ? ut.getXp() : 0;
            result.computeIfAbsent(ut.getId().getUserId(), key -> new LinkedHashMap<>()).merge(tag, xp, Math::max);
        }
        for (UserTagFact fact : userTagFactRepository.findByUserUidIn(uids)) {
            if (fact.getCapability() == null) {
                continue;
            }
            String tag = normalizeTag(fact.getCapability().getDisplayName());
            int derivedXp = fact.getXp() != null ? fact.getXp() : 0;
            if (Boolean.TRUE.equals(fact.getSelected())) {
                derivedXp = Math.max(derivedXp, 60);
            }
            if (Boolean.TRUE.equals(fact.getVerified())) {
                derivedXp = Math.max(derivedXp, 180);
            }
            String userId = fact.getUser() != null ? fact.getUser().getUid() : null;
            if (userId == null) {
                continue;
            }
            result.computeIfAbsent(userId, key -> new LinkedHashMap<>()).merge(tag, derivedXp, Math::max);
        }
        return result;
    }

    private Map<String, List<TeamMember>> loadMembershipsByUser(Collection<String> uids) {
        if (uids == null || uids.isEmpty()) {
            return Collections.emptyMap();
        }
        return teamMemberRepository.findByUserUidInWithTeamAndCompetition(uids).stream()
                .collect(Collectors.groupingBy(tm -> tm.getUser().getUid()));
    }

    private Map<String, List<UserAward>> loadAwardsByUser(Collection<String> uids) {
        if (uids == null || uids.isEmpty()) {
            return Collections.emptyMap();
        }
        return userAwardRepository.findByUserUidIn(uids).stream()
                .collect(Collectors.groupingBy(award -> award.getUser().getUid()));
    }

    private Map<Long, List<CompetitionAward>> loadCompetitionAwards(Collection<List<TeamMember>> membershipsByUser) {
        Set<Long> competitionIds = new HashSet<>();
        for (List<TeamMember> memberships : membershipsByUser) {
            for (TeamMember tm : memberships) {
                Team team = tm.getTeam();
                if (team.getAward() != null && !team.getAward().isEmpty() && team.getCompetition() != null) {
                    competitionIds.add(team.getCompetition().getId());
                }
            }
        }
        if (competitionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 一次性把获奖竞赛的领域标签装入持久化上下文，后续 getCompetitionDomainNames 不再逐条查库
        competitionRepository.findAllWithDomainTagsByIdIn(competitionIds);
        return competitionAwardRepository.findByCompetitionIdIn(competitionIds).stream()
                .collect(Collectors.groupingBy(award -> award.getCompetition().getId()));
    }

    private Map<String, Double> calculateCapabilityVector(UserProfile profile,
                                                          Map<String, Integer> baseXp,
                                                          List<TeamMember> memberships,
                                                          List<UserAward> awards,
                                                          Map<Long, List<CompetitionAward>> competitionAwards) {
        Map<String, Double> vector = new HashMap<>();
        Map<String, Set<String>> skillToDomain = getSkillToDomainMap();

        Map<String, Integer> tagXP = new LinkedHashMap<>(baseXp == null ? Collections.emptyMap() : baseXp);

        for (TeamMember tm : memberships) {
            Team team = tm.getTeam();
            if (team.getAward() != null && !team.getAward().isEmpty()) {
                Competition comp = team.getCompetition();
                LocalDateTime awardDate = comp.getConclusionTime() != null ? comp.getConclusionTime() : comp.getCreateTime();
                int grantedXP = calculateAwardXP(comp.getLevel(), team.getAward(), awardDate,
                        competitionAwards.getOrDefault(comp.getId(), Collections.emptyList()));

                for (String domainTag : getCompetitionDomainNames(comp)) {
                    tagXP.put(domainTag, tagXP.getOrDefault(domainTag, 0) + grantedXP);
                }
                for (String capabilityTag : getCompetitionCapabilityNames(comp)) {
                    tagXP.put(capabilityTag, tagXP.getOrDefault(capabilityTag, 0) + grantedXP);
                }
            }
        }

        if (awards != null) {
            for (UserAward award : awards) {
                String awardStr = award.getAwardName();
                if (awardStr == null || awardStr.trim().isEmpty()) continue;
                int grantedXP = calculateAwardXP(null, awardStr, null);
                if (grantedXP <= 0) grantedXP = 30;

                for (String tag : tagXP.keySet()) {
                    if (awardStr.toLowerCase().contains(tag.toLowerCase())) {
                        String nTag = normalizeTag(tag);
                        tagXP.put(nTag, tagXP.getOrDefault(nTag, 0) + grantedXP);
                    }
                }
            }
        }

        for (Map.Entry<String, Integer> entry : tagXP.entrySet()) {
            String tag = entry.getKey();
            int star = xpToStarLevel(entry.getValue());

            double weight = 1.0;
            if (star == 1) weight = 3.0;
            else if (star == 2) weight = 5.0;
            else if (star == 3) weight = 10.0;

            vector.put(tag, vector.getOrDefault(tag, 0.0) + weight);

            Set<String> domains = skillToDomain.get(tag);
            if (domains != null) {
                for (String domain : domains) {
                    vector.put(domain, vector.getOrDefault(domain, 0.0) + (weight * 0.2));
                }
            }
        }

        return vector;
    }

    private double calculateCosineSimilarity(Map<String, Double> vec1, Map<String, Double> vec2) {
        if (vec1.isEmpty() || vec2.isEmpty()) return 0.0;
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;
        for (Map.Entry<String, Double> entry : vec1.entrySet()) {
            dotProduct += entry.getValue() * vec2.getOrDefault(entry.getKey(), 0.0);
            norm1 += Math.pow(entry.getValue(), 2);
        }
        for (double val : vec2.values()) {
            norm2 += Math.pow(val, 2);
        }
        if (norm1 == 0 || norm2 == 0) return 0.0;
        return dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    private List<String> generateMatchReasons(Collection<String> requiredTags, Map<String, Double> userVector, UserProfile profile) {
        List<String> reasons = new ArrayList<>();
        List<String> matchedSkills = requiredTags.stream()
                .filter(userVector::containsKey)
                .collect(Collectors.toList());
        if (!matchedSkills.isEmpty()) {
            reasons.add("具备要求的核心技能: " + String.join(", ", matchedSkills));
        }
        long highWeightCount = userVector.entrySet().stream()
                .filter(e -> e.getValue() > 2.0)
                .count();
        if (highWeightCount > 0) {
            reasons.add("在相关领域拥有丰富的参赛获奖经验");
        }
        userVector.entrySet().stream()
                .filter(e -> requiredTags.contains(e.getKey()) && e.getValue() > 5.0)
                .findFirst()
                .ifPresent(e -> reasons.add("该同学具备极强的 " + e.getKey() + " 专项能力"));
        return reasons;
    }

    public double getAwardWeight(String award) {
        String a = award.toLowerCase();
        if (a.contains("一等奖") || a.contains("first") || a.contains("金奖") || a.contains("champion")) return 5.0;
        if (a.contains("二等奖") || a.contains("second") || a.contains("银奖")) return 3.0;
        if (a.contains("三等奖") || a.contains("third") || a.contains("铜奖")) return 1.5;
        return 0.5;
    }

    public double getLevelWeight(String level) {
        if (level == null) return 1.0;
        switch (level.toLowerCase()) {
            case "international": return 3.0;
            case "national": return 2.0;
            case "provincial": return 1.5;
            case "school": return 1.0;
            default: return 1.0;
        }
    }

    public int calculateAwardXP(Competition competition, String award, LocalDateTime earnedDate) {
        return calculateAwardXP(competition != null ? competition.getLevel() : null, award, earnedDate,
                competition != null ? competition.getAwards() : null);
    }

    /** 与 {@link #calculateAwardXP(Competition, String, LocalDateTime)} 等价，但奖档列表由调用方批量预取。 */
    private int calculateAwardXP(String level, String award, LocalDateTime earnedDate, List<CompetitionAward> awardParams) {
        if (award == null) return 0;
        String a = award.toLowerCase();
        double levelMult = getLevelWeight(level); 
        if (level == null || level.isEmpty()) {
            if (a.contains("国际") || a.contains("international")) levelMult = 3.0;
            else if (a.contains("国家") || a.contains("national") || a.contains("全国")) levelMult = 2.0;
            else if (a.contains("省") || a.contains("provincial")) levelMult = 1.5;
            else if (a.contains("校") || a.contains("school") || a.contains("院")) levelMult = 1.0;
        }
        double finalXP = 0;
        int matchedPriority = -1;
        if (awardParams != null) {
            for (CompetitionAward awardParam : awardParams) {
                String paramName = awardParam.getName();
                if (paramName != null && (paramName.equalsIgnoreCase(award) || award.toLowerCase().contains(paramName.toLowerCase()))) {
                    if (paramName.contains("一等")) matchedPriority = 2;
                    else if (paramName.contains("二等")) matchedPriority = 3;
                    else if (paramName.contains("三等")) matchedPriority = 4;
                    else if (paramName.contains("特等") || paramName.contains("金奖")) matchedPriority = 1;
                    break;
                }
            }
        }
        if (matchedPriority == 1) finalXP = 80 * levelMult;
        else if (matchedPriority == 2) finalXP = 60 * levelMult;
        else if (matchedPriority == 3) finalXP = 40 * levelMult;
        else if (matchedPriority == 4) finalXP = 20 * levelMult;
        else {
            if (a.contains("特等奖") || a.contains("grand") || a.contains("special") || a.contains("冠军") || a.contains("特等")) finalXP = 80 * levelMult;
            else if (a.contains("一等奖") || a.contains("first") || a.contains("金奖") || a.contains("一等")) finalXP = 60 * levelMult;
            else if (a.contains("二等奖") || a.contains("second") || a.contains("银奖") || a.contains("二等")) finalXP = 40 * levelMult;
            else if (a.contains("三等奖") || a.contains("third") || a.contains("铜奖") || a.contains("三等")) finalXP = 20 * levelMult;
            else {
                if (levelMult >= 3.0) finalXP = 12;
                else if (levelMult >= 2.0) finalXP = 8;
                else if (levelMult >= 1.5) finalXP = 5;
                else finalXP = 2;
            }
        }
        if (earnedDate != null) {
            long years = java.time.temporal.ChronoUnit.YEARS.between(earnedDate, LocalDateTime.now());
            if (years > 0) finalXP = finalXP * Math.pow(0.8, years);
        }
        return (int) Math.round(finalXP);
    }

    public int xpToStarLevel(int xp) {
        if (xp >= 500) return 3;
        if (xp >= 250) return 2;
        return 1;
    }

    public void populateSkillProfile(String userId, UserProfile profile, 
                                     java.util.function.Consumer<java.util.Map<String, Integer>> levelsSetter,
                                     java.util.function.Consumer<java.util.Map<String, Integer>> xpSetter,
                                     java.util.function.Consumer<java.util.Map<String, Integer>> endorsementsSetter,
                                     java.util.function.Consumer<java.util.Set<String>> verifiedSetter,
                                     java.util.function.Consumer<java.util.List<String>> recommendedSetter) {
        
        Map<String, Integer> accumulatedXP = new HashMap<>();
        Set<String> verifiedTags = new HashSet<>();
        accumulatedXP.putAll(getUserCapabilityXp(profile));
        verifiedTags.addAll(getVerifiedCapabilityNames(profile));

        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        for (TeamMember tm : memberships) {
            Team team = tm.getTeam();
            if (team.getAward() != null && !team.getAward().isEmpty()) {
                Competition comp = team.getCompetition();
                LocalDateTime awardDate = comp.getConclusionTime() != null ? comp.getConclusionTime() : comp.getCreateTime();
                int grantedXP = calculateAwardXP(comp, team.getAward(), awardDate);
                
                for (String normalized : getCompetitionCapabilityNames(comp)) {
                    if (getLevelWeight(comp.getLevel()) >= 2.0 && getAwardWeight(team.getAward()) >= 3.0) {
                        verifiedTags.add(normalized.toLowerCase());
                    }
                    accumulatedXP.put(normalized, accumulatedXP.getOrDefault(normalized, 0) + grantedXP);
                }
            }
        }

        if (profile != null && profile.getAwards() != null) {
            for (UserAward award : profile.getAwards()) {
                String awardStr = award.getAwardName();
                if (awardStr == null || awardStr.trim().isEmpty()) continue;
                int grantedXP = calculateAwardXP(null, awardStr, null);
                if (grantedXP <= 0) grantedXP = 30;

                List<ExpertTag> allExpertTags = expertTagRepository.findAll();
                String normalizedAward = awardStr.toLowerCase();
                
                for (ExpertTag et : allExpertTags) {
                    String domainName = et.getName().toLowerCase();
                    if (normalizedAward.contains(domainName)) {
                        accumulatedXP.put(domainName, accumulatedXP.getOrDefault(domainName, 0) + grantedXP);
                    }
                    if (et.getRelatedTags() != null) {
                        for (ExpertTag related : et.getRelatedTags()) {
                            if (normalizedAward.contains(related.getName().toLowerCase())) {
                                accumulatedXP.put(related.getName().toLowerCase(), accumulatedXP.getOrDefault(related.getName().toLowerCase(), 0) + grantedXP);
                            }
                        }
                    }
                }
            }
        }

        Map<String, Integer> computedSkillLevels = new HashMap<>();
        List<String> recommendedTags = new ArrayList<>();
        Set<String> userSkillTags = getExplicitCapabilityNames(profile).stream()
                .map(tag -> tag.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        accumulatedXP.forEach((tag, xp) -> {
            int star = xpToStarLevel(xp);
            computedSkillLevels.put(tag, star);
            if (star >= 1 && !userSkillTags.contains(tag)) {
                recommendedTags.add(tag);
            }
        });

        levelsSetter.accept(computedSkillLevels);
        xpSetter.accept(accumulatedXP);
        verifiedSetter.accept(verifiedTags);
        recommendedSetter.accept(recommendedTags);

        Map<String, Integer> endorsements = new HashMap<>();
        List<Object[]> counts = peerEndorsementRepository.countEndorsementsBySkill(userId);
        for (Object[] row : counts) {
            endorsements.put((String) row[0], ((Long) row[1]).intValue());
        }
        endorsementsSetter.accept(endorsements);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_TEAMMATES, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_ADVISORS, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_COMPETITIONS, allEntries = true)
    })
    public void syncAllUsersAwardXP() {
        List<UserProfile> profiles = userProfileRepository.findAll();
        for (UserProfile profile : profiles) {
            syncUserAwardXP(profile);
        }
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_TEAMMATES, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_ADVISORS, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_COMPETITIONS, allEntries = true)
    })
    public void syncUserAwardXP(UserProfile profile) {
        populateSkillProfile(profile.getUserId(), profile, l -> {}, xpMap -> {
            for (Map.Entry<String, Integer> entry : xpMap.entrySet()) {
                expertTagRepository.findByName(entry.getKey()).ifPresent(et -> {
                    UserExpertTag.UserExpertTagId id = new UserExpertTag.UserExpertTagId(profile.getUserId(), et.getId());
                    UserExpertTag ut = userExpertTagRepository.findById(id).orElse(new UserExpertTag());
                    if (ut.getId() == null) {
                        ut.setId(id);
                        ut.setUser(profile.getUser());
                        ut.setExpertTag(et);
                    }
                    ut.setXp(entry.getValue());
                    ut.setLevel(xpToStarLevel(entry.getValue()));
                    userExpertTagRepository.save(ut);
                });
                tagRepository.findByNameZhIgnoreCase(entry.getKey()).ifPresent(tag -> {
                    UserTagFact fact = userTagFactRepository
                            .findByUserUidAndCapabilityIdAndSource(profile.getUserId(), tag.getId(), UserTagFact.SOURCE_SYSTEM_INFERRED)
                            .orElseGet(UserTagFact::new);
                    if (fact.getId() == null) {
                        fact.setUser(profile.getUser());
                        fact.setCapability(tag);
                        fact.setSource(UserTagFact.SOURCE_SYSTEM_INFERRED);
                    }
                    fact.setSelected(false);
                    fact.setVerified(false);
                    fact.setConfidence(0.75);
                    fact.setXp(entry.getValue());
                    fact.setLevel(xpToStarLevel(entry.getValue()));
                    fact.setLastEvidenceTime(LocalDateTime.now());
                    userTagFactRepository.save(fact);
                });
            }
        }, e -> {}, v -> {}, r -> {});
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_TEAMMATES, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_ADVISORS, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_COMPETITIONS, allEntries = true)
    })
    public void grantSkillXP(String userId, List<String> tagNames, int amount) {
        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null) return;

        for (String tagName : tagNames) {
            expertTagRepository.findByName(tagName).ifPresent(et -> {
                UserExpertTag.UserExpertTagId id = new UserExpertTag.UserExpertTagId(userId, et.getId());
                UserExpertTag ut = userExpertTagRepository.findById(id).orElse(new UserExpertTag());
                if (ut.getId() == null) {
                    ut.setId(id);
                    ut.setUser(profile.getUser());
                    ut.setExpertTag(et);
                }
                ut.setXp(ut.getXp() + amount);
                ut.setLevel(xpToStarLevel(ut.getXp()));
                userExpertTagRepository.save(ut);
            });
            tagRepository.findByNameZhIgnoreCase(tagName).ifPresent(tag -> {
                UserTagFact fact = userTagFactRepository
                        .findByUserUidAndCapabilityIdAndSource(userId, tag.getId(), UserTagFact.SOURCE_ADMIN_GRANTED)
                        .orElseGet(UserTagFact::new);
                if (fact.getId() == null) {
                    fact.setUser(profile.getUser());
                    fact.setCapability(tag);
                    fact.setSource(UserTagFact.SOURCE_ADMIN_GRANTED);
                }
                fact.setSelected(false);
                fact.setVerified(true);
                fact.setConfidence(1.0);
                fact.setXp((fact.getXp() != null ? fact.getXp() : 0) + amount);
                fact.setLevel(xpToStarLevel(fact.getXp()));
                fact.setLastEvidenceTime(LocalDateTime.now());
                userTagFactRepository.save(fact);
            });
        }
    }

    public String normalizeTag(String tag) {
        if (tag == null) return null;
        int idx = tag.lastIndexOf('_');
        if (idx > 0 && (tag.endsWith("_one_star") || tag.endsWith("_two_star") || tag.endsWith("_three_star")
                || tag.endsWith("_no_star") || tag.endsWith("_ONE_STAR") || tag.endsWith("_TWO_STAR")
                || tag.endsWith("_THREE_STAR"))) {
            return tag.substring(0, idx);
        }
        return tag.trim();
    }

    private UserResponse mapToUserResponse(User user, UserProfile profile) {
        return mapToUserResponse(user, profile, getUserCapabilityNames(profile));
    }

    private UserResponse mapToUserResponse(User user, UserProfile profile, Set<String> skillTags) {
        UserResponse response = new UserResponse();
        BeanUtils.copyProperties(user, response);
        response.setRoles(user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet()));
        response.setStatus(user.isEnabled() ? 1 : 0);
        response.setRealName(profile.getRealName());
        response.setMajor(profile.getMajor());
        response.setTitle(profile.getTitle());
        response.setSkillTags(new ArrayList<>(skillTags));
        if (profile.getDepartment() != null) {
            response.setDepartmentId(profile.getDepartment().getId());
            response.setDepartmentName(profile.getDepartment().getName());
        }
        return response;
    }

    @Cacheable(cacheNames = RedisConfig.CACHE_REC_ADVISORS, key = "'user:' + #userId")
    public List<UserProfile> getRecommendedAdvisors(String userId) {
        // Find the most recent team for this user
        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        if (memberships.isEmpty()) return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型

        Team latestTeam = memberships.get(0).getTeam();
        // Find if there's any active recruitment for this team
        List<TeamRecruitment> recruitments = recruitmentRepository.findByTeamIdAndStatus(latestTeam.getId(), 1);
        if (!recruitments.isEmpty()) {
            return getRecommendedAdvisors(recruitments.get(0).getId());
        }

        // Fallback: recommend based on user's own tags
        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null) return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型

        Set<String> userTags = getUserCapabilityNames(profile);
        return scoreAdvisors(userTags, null);
    }

    @Cacheable(cacheNames = RedisConfig.CACHE_REC_ADVISORS, key = "'recruitment:' + #recruitmentId")
    public List<UserProfile> getRecommendedAdvisors(Long recruitmentId) {
        TeamRecruitment recruitment = recruitmentRepository.findById(Objects.requireNonNull(recruitmentId)).orElse(null);
        if (recruitment == null) return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型
        Set<String> requiredTags = getRecruitmentCapabilityNames(recruitment);
        Long competitionDepartmentId = recruitment.getTeam().getCompetition().getDepartment() != null
                ? recruitment.getTeam().getCompetition().getDepartment().getId()
                : null;
        return scoreAdvisors(requiredTags, competitionDepartmentId);
    }

    /**
     * 教师候选池在数据库侧按角色过滤，标签/评审领域/能力全部批量预取，
     * 候选人循环内不再触发任何查询。
     */
    private List<UserProfile> scoreAdvisors(Set<String> requiredTags, Long bonusDepartmentId) {
        List<UserProfile> teachers = userProfileRepository.findByRoleCode(ROLE_TEACHER);
        if (teachers.isEmpty()) {
            return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型
        }
        List<String> teacherIds = teachers.stream().map(UserProfile::getUserId).toList();
        Map<String, Map<String, Integer>> xpByUser = loadCapabilityXpByUser(teacherIds);
        Map<String, Set<String>> reviewDomainsByUser = loadReviewDomainsByUser(teachers);
        Map<String, Set<String>> domainToSkill = getDomainToSkillMap();

        return teachers.stream()
                .map(profile -> {
                    double score = 0.0;
                    Set<String> reviewDomains = reviewDomainsByUser.getOrDefault(profile.getUserId(), Collections.emptySet());
                    Set<String> expertCapabilities = xpByUser.getOrDefault(profile.getUserId(), Collections.emptyMap()).keySet();
                    if (reviewDomains.isEmpty() && expertCapabilities.isEmpty()) return new AbstractMap.SimpleEntry<>(profile, 0.0);
                    for (String etName : reviewDomains) {
                        if (requiredTags.contains(etName)) score += 5.0;
                        Set<String> associatedSkills = domainToSkill.get(normalizeTag(etName));
                        if (associatedSkills != null) {
                            long overlap = requiredTags.stream().filter(associatedSkills::contains).count();
                            score += overlap * 2.0;
                        }
                    }
                    long directCapabilityOverlap = expertCapabilities.stream().filter(requiredTags::contains).count();
                    score += directCapabilityOverlap * 2.0;
                    if (bonusDepartmentId != null &&
                            profile.getDepartment() != null &&
                            bonusDepartmentId.equals(profile.getDepartment().getId())) {
                        score += 3.0;
                    }
                    return new AbstractMap.SimpleEntry<>(profile, score);
                })
                .filter(entry -> entry.getValue() > 0)
                .sorted((e1, e2) -> Double.compare(e2.getValue(), e1.getValue()))
                .map(Map.Entry::getKey)
                .limit(10)
                .collect(Collectors.toList());
    }

    private Map<String, Set<String>> loadReviewDomainsByUser(List<UserProfile> profiles) {
        Map<String, Set<String>> result = new HashMap<>();
        if (profiles == null || profiles.isEmpty()) {
            return result;
        }
        List<String> ids = profiles.stream().map(UserProfile::getUserId).toList();
        // 先把 user_review_domains 一次性装入持久化上下文，避免逐个 profile 懒加载
        userProfileRepository.findAllWithReviewDomainsByIdIn(ids);

        Map<String, Set<String>> expertFallback = new HashMap<>();
        for (UserExpertTag ut : userExpertTagRepository.findByUserIdInWithExpertTag(ids)) {
            if (ut.getExpertTag() == null || !ExpertTagCatalog.DOMAIN_GROUP.equals(ut.getExpertTag().getGroupName())) {
                continue;
            }
            expertFallback.computeIfAbsent(ut.getId().getUserId(), key -> new LinkedHashSet<>())
                    .add(normalizeTag(ut.getExpertTag().getName()));
        }
        for (UserProfile profile : profiles) {
            Set<String> domains = new LinkedHashSet<>();
            if (profile.getReviewDomains() != null) {
                profile.getReviewDomains().stream()
                        .filter(Objects::nonNull)
                        .map(Tag::getDisplayName)
                        .map(this::normalizeTag)
                        .forEach(domains::add);
            }
            if (domains.isEmpty()) {
                domains.addAll(expertFallback.getOrDefault(profile.getUserId(), Collections.emptySet()));
            }
            result.put(profile.getUserId(), domains);
        }
        return result;
    }

    @Cacheable(cacheNames = RedisConfig.CACHE_REC_COMPETITIONS, key = "#userId")
    public List<CompetitionResponse> getRecommendedCompetitions(String userId) {
        UserProfile profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile == null) return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型
        Set<String> userTags = getUserCapabilityNames(profile);
        Map<String, Integer> skillXp = getUserCapabilityXp(profile);
        Map<String, Integer> skillLevels = new HashMap<>();
        skillXp.forEach((tag, xp) -> skillLevels.put(tag, xpToStarLevel(xp)));
        Long userDeptId = profile.getDepartment() != null ? profile.getDepartment().getId() : null;
        Set<String> userDomains = new HashSet<>(getUserReviewDomainNames(profile));
        for (String skill : userTags) {
            Set<String> domains = getSkillToDomainMap().get(normalizeTag(skill));
            if (domains != null) userDomains.addAll(domains);
        }
        Map<String, Set<String>> domainToSkill = getDomainToSkillMap();
        LocalDateTime now = LocalDateTime.now();
        List<Competition> allCompetitions = competitionRepository.findActiveCompetitions(null);
        return allCompetitions.stream()
                .filter(comp -> !Competition.STATUS_ENDED.equals(comp.getStatus()) && !Competition.STATUS_CANCELLED.equals(comp.getStatus()))
                .filter(comp -> comp.getRegEndTime() == null || comp.getRegEndTime().isAfter(now))
                .map(comp -> {
                    double score = 0.0;
                    List<String> reasons = new ArrayList<>();
                    if (userDeptId != null && comp.getDepartment() != null && comp.getDepartment().getId().equals(userDeptId)) {
                        score += 15.0;
                        reasons.add("该竞赛由您所在的学院举办");
                    }
                    Set<String> competitionDomains = getCompetitionDomainNames(comp);
                    Set<String> competitionCapabilities = getCompetitionCapabilityNames(comp);
                    for (String etName : competitionCapabilities) {
                            if (userTags.contains(etName)) {
                                double skillWeight = 3.0;
                                int level = skillLevels.getOrDefault(normalizeTag(etName), 1);
                                if (level > 1) skillWeight += (level - 1) * 1.0;
                                int xp = skillXp.getOrDefault(normalizeTag(etName), 0);
                                skillWeight += (xp / 100.0) * 0.5;
                                score += skillWeight;
                                if (reasons.size() < 3) reasons.add("匹配您的核心技能: " + etName);
                            }
                    }
                    for (String domainName : competitionDomains) {
                        Set<String> relatedCapabilities = domainToSkill.getOrDefault(normalizeTag(domainName), Collections.emptySet());
                        long matchedSkills = userTags.stream().map(this::normalizeTag).filter(relatedCapabilities::contains).count();
                        if (matchedSkills > 0) {
                            score += matchedSkills * 1.5;
                            if (reasons.size() < 3) reasons.add("符合您的专业领域: " + domainName);
                        }
                        if (userDomains.stream().map(this::normalizeTag).anyMatch(normalizeTag(domainName)::equals)) {
                            score += 2.0;
                            if (reasons.size() < 3 && !reasons.contains("符合您的专家领域: " + domainName)) reasons.add("符合您的专家领域: " + domainName);
                        }
                    }
                    int totalXp = skillXp.values().stream().mapToInt(Integer::intValue).sum();
                    if (totalXp > 500) {
                        if ("national".equalsIgnoreCase(comp.getLevel()) || "international".equalsIgnoreCase(comp.getLevel())) score += 5.0;
                    }
                    CompetitionResponse response = mapCompetitionToResponse(comp);
                    response.setMatchScore(score);
                    response.setMatchReason(String.join("; ", reasons));
                    return response;
                })
                .filter(res -> res.getMatchScore() > 0)
                .sorted((r1, r2) -> Double.compare(r2.getMatchScore(), r1.getMatchScore()))
                .limit(10)
                .collect(Collectors.toList());
    }

    private CompetitionResponse mapCompetitionToResponse(Competition competition) {
        if (competition == null) {
            return null;
        }

        CompetitionResponse response = new CompetitionResponse();
        response.setId(competition.getId());
        response.setTitle(competition.getTitle());
        response.setCoverUrl(competition.getCoverUrl());
        response.setType(competition.getType());
        response.setLevel(competition.getLevel());
        response.setHostUnit(competition.getHostUnit());
        response.setDescription(competition.getDescription());
        response.setRules(competition.getRules());
        response.setStatus(competition.getStatus());
        response.setCreatedBy(competition.getCreatedBy());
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

        if (competition.getDepartment() != null) {
            response.setDepartmentId(competition.getDepartment().getId());
            response.setDepartmentName(competition.getDepartment().getName());
        }

        if (competition.getScoringItems() != null) {
            response.setScoringParams(competition.getScoringItems().stream().map(item -> {
                Map<String, Object> map = new HashMap<>();
                map.put("name", item.getName());
                map.put("weight", item.getWeight());
                map.put("description", item.getDescription());
                return map;
            }).collect(Collectors.toList()));
        }

        if (competition.getAwards() != null) {
            response.setAwardParams(competition.getAwards().stream().map(item -> {
                Map<String, Object> map = new HashMap<>();
                map.put("name", item.getName());
                map.put("count", item.getCount());
                map.put("description", item.getDescription());
                return map;
            }).collect(Collectors.toList()));
        }

        Set<String> competitionDomains = getCompetitionDomainNames(competition);
        if (!competitionDomains.isEmpty()) {
            response.setExpertTags(new LinkedHashSet<>(competitionDomains));
            response.setTags(new ArrayList<>(competitionDomains));
        } else if (competition.getExpertTags() != null) {
            response.setExpertTags(competition.getExpertTags().stream()
                    .map(ExpertTag::getName)
                    .collect(Collectors.toSet()));
        }

        return response;
    }

    public Set<String> getUserCapabilityNames(UserProfile profile) {
        return new LinkedHashSet<>(getUserCapabilityXp(profile).keySet());
    }

    public Set<String> getExplicitCapabilityNames(UserProfile profile) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        if (profile == null) {
            return names;
        }
        for (UserTagFact fact : getUserTagFacts(profile)) {
            if (fact.getCapability() == null) {
                continue;
            }
            if (Boolean.TRUE.equals(fact.getSelected()) || UserTagFact.SOURCE_USER_SELECTED.equals(fact.getSource())) {
                names.add(normalizeTag(fact.getCapability().getDisplayName()));
            }
        }
        if (names.isEmpty() && profile.getUserExpertTags() != null) {
            names.addAll(profile.getUserExpertTags().stream()
                    .map(UserExpertTag::getExpertTag)
                    .filter(Objects::nonNull)
                    .map(ExpertTag::getName)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        return names;
    }

    public Set<String> getUserReviewDomainNames(UserProfile profile) {
        LinkedHashSet<String> domains = new LinkedHashSet<>();
        if (profile == null) {
            return domains;
        }
        if (profile.getReviewDomains() != null) {
            domains.addAll(profile.getReviewDomains().stream()
                    .filter(Objects::nonNull)
                    .map(Tag::getDisplayName)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        if (domains.isEmpty() && profile.getUserExpertTags() != null) {
            domains.addAll(profile.getUserExpertTags().stream()
                    .map(UserExpertTag::getExpertTag)
                    .filter(Objects::nonNull)
                    .filter(tag -> ExpertTagCatalog.DOMAIN_GROUP.equals(tag.getGroupName()))
                    .map(ExpertTag::getName)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        return domains;
    }

    public Set<String> getCompetitionDomainNames(Competition competition) {
        LinkedHashSet<String> domains = new LinkedHashSet<>();
        if (competition == null) {
            return domains;
        }
        if (competition.getDomainTags() != null && !competition.getDomainTags().isEmpty()) {
            domains.addAll(competition.getDomainTags().stream()
                    .filter(Objects::nonNull)
                    .map(Tag::getDisplayName)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        if (domains.isEmpty() && competition.getExpertTags() != null) {
            domains.addAll(competition.getExpertTags().stream()
                    .filter(Objects::nonNull)
                    .map(ExpertTag::getName)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        return domains;
    }

    public Set<String> getCompetitionCapabilityNames(Competition competition) {
        LinkedHashSet<String> capabilities = new LinkedHashSet<>();
        if (competition == null) {
            return capabilities;
        }
        if (competition.getDomainTags() != null) {
            for (Tag domain : competition.getDomainTags()) {
                if (domain == null || domain.getCapabilityTags() == null) {
                    continue;
                }
                capabilities.addAll(domain.getCapabilityTags().stream()
                        .filter(Objects::nonNull)
                        .map(Tag::getDisplayName)
                        .map(this::normalizeTag)
                        .collect(Collectors.toCollection(LinkedHashSet::new)));
            }
        }
        if (capabilities.isEmpty() && competition.getExpertTags() != null) {
            for (ExpertTag tag : competition.getExpertTags()) {
                if (tag == null) {
                    continue;
                }
                if (ExpertTagCatalog.SKILL_GROUP.equals(tag.getGroupName())) {
                    capabilities.add(normalizeTag(tag.getName()));
                }
                if (tag.getRelatedTags() != null) {
                    capabilities.addAll(tag.getRelatedTags().stream()
                            .filter(Objects::nonNull)
                            .map(ExpertTag::getName)
                            .map(this::normalizeTag)
                            .collect(Collectors.toCollection(LinkedHashSet::new)));
                }
            }
        }
        return capabilities;
    }

    public Set<String> getRecruitmentCapabilityNames(TeamRecruitment recruitment) {
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        if (recruitment == null) {
            return tags;
        }
        if (recruitment.getRequiredCapabilityEntities() != null && !recruitment.getRequiredCapabilityEntities().isEmpty()) {
            tags.addAll(recruitment.getRequiredCapabilityEntities().stream()
                    .filter(Objects::nonNull)
                    .map(Tag::getDisplayName)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        if (tags.isEmpty() && recruitment.getRequiredTags() != null) {
            tags.addAll(recruitment.getRequiredTags().stream()
                    .filter(Objects::nonNull)
                    .map(this::normalizeTag)
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
        }
        return tags;
    }

    private List<UserTagFact> getUserTagFacts(UserProfile profile) {
        if (profile == null || profile.getUserId() == null) {
            return new ArrayList<>(); // 必须是可变实现：Collections$EmptyList 是 final 类，缓存 JSON 反序列化会丢类型
        }
        return userTagFactRepository.findByUserUid(profile.getUserId());
    }

    private Map<String, Integer> getUserCapabilityXp(UserProfile profile) {
        LinkedHashMap<String, Integer> tagXP = new LinkedHashMap<>();
        if (profile == null) {
            return tagXP;
        }

        if (profile.getUserExpertTags() != null) {
            for (UserExpertTag ut : profile.getUserExpertTags()) {
                if (ut.getExpertTag() == null) {
                    continue;
                }
                String tag = normalizeTag(ut.getExpertTag().getName());
                tagXP.put(tag, Math.max(tagXP.getOrDefault(tag, 0), ut.getXp() != null ? ut.getXp() : 0));
            }
        }

        for (UserTagFact fact : getUserTagFacts(profile)) {
            if (fact.getCapability() == null) {
                continue;
            }
            String tag = normalizeTag(fact.getCapability().getDisplayName());
            int derivedXp = fact.getXp() != null ? fact.getXp() : 0;
            if (Boolean.TRUE.equals(fact.getSelected())) {
                derivedXp = Math.max(derivedXp, 60);
            }
            if (Boolean.TRUE.equals(fact.getVerified())) {
                derivedXp = Math.max(derivedXp, 180);
            }
            tagXP.put(tag, Math.max(tagXP.getOrDefault(tag, 0), derivedXp));
        }

        return tagXP;
    }

    private Set<String> getVerifiedCapabilityNames(UserProfile profile) {
        LinkedHashSet<String> verified = new LinkedHashSet<>();
        if (profile == null) {
            return verified;
        }
        for (UserTagFact fact : getUserTagFacts(profile)) {
            if (fact.getCapability() != null && Boolean.TRUE.equals(fact.getVerified())) {
                verified.add(normalizeTag(fact.getCapability().getDisplayName()).toLowerCase(Locale.ROOT));
            }
        }
        return verified;
    }
}
