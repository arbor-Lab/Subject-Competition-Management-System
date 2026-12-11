package com.example.subject_competition_management_system.cache;

import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.Tag;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamApplication;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.TeamRecruitment;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.entity.UserTagFact;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.TagRepository;
import com.example.subject_competition_management_system.repository.TeamApplicationRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserTagFactRepository;
import com.example.subject_competition_management_system.service.RecommendationService;
import com.example.subject_competition_management_system.service.TeamService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 真实 Redis 的 Cache-Aside 验收测试。
 *
 * <p>需要本机 6380 端口的 Redis（避免干扰默认 6379），并显式开启：</p>
 * <pre>
 *   redis-server --port 6380 --save '' --daemonize yes
 *   ./mvnw test -Dtest=RedisCacheIntegrationTest -Dscms.redis.it=true
 * </pre>
 * <p>断言三件事：第一次调用查库并写入缓存、第二次调用零 SQL（命中）、清缓存后重新查库。</p>
 */
@EnabledIfSystemProperty(named = "scms.redis.it", matches = "true")
@SpringBootTest(properties = {
        "spring.cache.type=redis",
        "spring.data.redis.host=127.0.0.1",
        "spring.data.redis.port=6380",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class RedisCacheIntegrationTest {

    private static final String PREFIX = "C";
    private static final java.util.concurrent.atomic.AtomicInteger RUN_SEQ =
            new java.util.concurrent.atomic.AtomicInteger();

    @Autowired
    private RecommendationService recommendationService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UserProfileRepository userProfileRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private TagRepository tagRepository;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private TeamMemberRepository teamMemberRepository;
    @Autowired
    private TeamRecruitmentRepository recruitmentRepository;
    @Autowired
    private CompetitionRepository competitionRepository;
    @Autowired
    private UserTagFactRepository userTagFactRepository;
    @Autowired
    private TeamApplicationRepository teamApplicationRepository;
    @Autowired
    private TeamService teamService;
    @Autowired
    private CacheManager cacheManager;
    @Autowired
    private RedisConnectionFactory redisConnectionFactory;
    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long recruitmentId;
    private Long teamId;
    private Long applicationId;
    private String studentUid;
    private String captainUid;

    @BeforeEach
    void setUp() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Role student = roleRepository.findAll().stream()
                    .filter(r -> "ROLE_STUDENT".equals(r.getRoleCode()))
                    .findFirst()
                    .orElseThrow();

            String uidBase = String.format("%s%02d", PREFIX, RUN_SEQ.incrementAndGet());
            Tag capability = new Tag();
            capability.setCode(uidBase + "-CAP");
            capability.setNameZh("算法设计");
            capability.setTagType(Tag.TYPE_CAPABILITY);
            capability.setStatus(Tag.STATUS_ACTIVE);
            capability = tagRepository.save(capability);

            Tag domain = new Tag();
            domain.setCode(uidBase + "-DOMAIN");
            domain.setNameZh("算法");
            domain.setTagType(Tag.TYPE_DOMAIN);
            domain.setStatus(Tag.STATUS_ACTIVE);
            domain.setCapabilityTags(new LinkedHashSet<>(List.of(capability)));
            domain = tagRepository.save(domain);

            Competition competition = new Competition();
            competition.setTitle("缓存验收竞赛");
            competition.setCoverUrl("/cover.png");
            competition.setType("TEAM");
            competition.setLevel("school");
            competition.setHostUnit("测试学院");
            competition.setDescription("简介");
            competition.setRules("规则");
            competition.setStatus(Competition.STATUS_PUBLISHED);
            competition.setCreatedBy("C000000001");
            LocalDateTime now = LocalDateTime.now();
            competition.setRegStartTime(now.minusDays(1));
            competition.setRegEndTime(now.plusDays(10));
            competition.setCompStartTime(now.plusDays(11));
            competition.setCompEndTime(now.plusDays(20));
            competition.setReviewStartTime(now.plusDays(21));
            competition.setReviewEndTime(now.plusDays(30));
            competition.setConclusionTime(now.plusDays(31));
            competition.setDomainTags(new LinkedHashSet<>(List.of(domain)));
            competition = competitionRepository.save(competition);

            Team team = new Team();
            team.setName("缓存测试队");
            team.setCompetition(competition);
            team.setStatus(Team.STATUS_GATHERING);
            team.setIsRecruiting(true);
            team = teamRepository.save(team);

            User captain = persistUser(uidBase + "M00001", "队长", student);
            persistProfile(captain, "队长");
            persistTagFact(captain, capability, 300);
            TeamMember captainMember = new TeamMember();
            captainMember.setTeam(team);
            captainMember.setUser(captain);
            captainMember.setRole("CAPTAIN");
            teamMemberRepository.save(captainMember);

            TeamRecruitment recruitment = new TeamRecruitment();
            recruitment.setTeam(team);
            recruitment.setRequirementDesc("需要算法");
            recruitment.setStatus(1);
            recruitment.setRequiredCapabilityEntities(new HashSet<>(List.of(capability)));
            recruitmentId = recruitmentRepository.save(recruitment).getId();

            List<User> candidates = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                User candidate = persistUser(String.format("%sS%05d", uidBase, i), "候选人" + i, student);
                persistProfile(candidate, "候选人" + i);
                persistTagFact(candidate, capability, 200 + i);
                candidates.add(candidate);
            }
            studentUid = candidates.get(0).getUid();
            captainUid = captain.getUid();
            teamId = team.getId();

            TeamApplication application = new TeamApplication();
            application.setTeam(team);
            application.setUser(candidates.get(0));
            application.setMessage("申请入队");
            application.setStatus("PENDING");
            applicationId = teamApplicationRepository.save(application).getId();

            entityManager.flush();
            entityManager.clear();
        });
        cacheManager.getCache("recTeammates").clear();
        cacheManager.getCache("recCompetitions").clear();
        statistics().clear();
    }

    @Test
    void teammateRecommendationIsCachedAndEvicted() {
        Cache cache = cacheManager.getCache("recTeammates");

        long firstPass = countStatements(() -> recommendationService.getRecommendedTeammates(recruitmentId));
        long secondPass = countStatements(() -> recommendationService.getRecommendedTeammates(recruitmentId));

        System.out.printf("[CACHE][teammates] first_sql=%d second_sql=%d%n", firstPass, secondPass);

        assertTrue(firstPass > 0, "首次调用应查库");
        assertEquals(0, secondPass, "第二次调用应命中缓存、零 SQL");

        // transactionAware 的 CacheManager 返回装饰器，统计要从被装饰的 RedisCache 上取
        Cache nativeCache = cache;
        if (nativeCache instanceof org.springframework.cache.transaction.TransactionAwareCacheDecorator decorator) {
            nativeCache = decorator.getTargetCache();
        }
        RedisCache redisCache = (RedisCache) nativeCache;
        var stats = redisCache.getStatistics();
        System.out.printf("[CACHE][teammates] hits=%d misses=%d keys=%s%n",
                stats.getHits(), stats.getMisses(), listKeys("scms::recTeammates::*"));
        assertTrue(stats.getHits() >= 1, "应记录到缓存命中");
        assertFalse(listKeys("scms::recTeammates::*").isEmpty(), "Redis 中应存在 recTeammates 键");

        cache.clear();
        long afterEvict = countStatements(() -> recommendationService.getRecommendedTeammates(recruitmentId));
        System.out.printf("[CACHE][teammates] after_clear_sql=%d%n", afterEvict);
        assertTrue(afterEvict > 0, "缓存清空后应重新查库");
    }

    @Test
    void competitionRecommendationIsCachedPerUser() {
        long firstPass = countStatements(() -> recommendationService.getRecommendedCompetitions(studentUid));
        long secondPass = countStatements(() -> recommendationService.getRecommendedCompetitions(studentUid));
        System.out.printf("[CACHE][competitions] first_sql=%d second_sql=%d keys=%s%n",
                firstPass, secondPass, listKeys("scms::recCompetitions::*"));

        assertTrue(firstPass > 0);
        assertEquals(0, secondPass, "同一用户第二次调用应命中缓存");
    }

    @Test
    void approvingAnApplicationEvictsTeammateCache() {
        long cached = countStatements(() -> recommendationService.getRecommendedTeammates(recruitmentId));
        List<String> beforeWrite = listKeys("scms::recTeammates::*");
        System.out.printf("[CACHE][evict] cached_sql=%d keys_before_write=%s%n", cached, beforeWrite);
        assertFalse(beforeWrite.isEmpty(), "首次推荐应写入缓存");

        teamService.handleApplication(applicationId, captainUid, true);

        List<String> afterWrite = listKeys("scms::recTeammates::*");
        System.out.printf("[CACHE][evict] keys_after_write=%s%n", afterWrite);
        assertTrue(afterWrite.isEmpty(), "审批入队后 recTeammates 缓存必须被清空，避免读到旧成员列表");

        long afterEvict = countStatements(() -> recommendationService.getRecommendedTeammates(recruitmentId));
        System.out.printf("[CACHE][evict] after_evict_sql=%d%n", afterEvict);
        assertTrue(afterEvict > 0, "缓存失效后必须重新查库");
    }

    private long countStatements(Runnable action) {
        statistics().clear();
        action.run();
        return statistics().getPrepareStatementCount();
    }

    private List<String> listKeys(String pattern) {
        try (var connection = redisConnectionFactory.getConnection()) {
            List<String> keys = new ArrayList<>();
            connection.keyCommands().keys(pattern.getBytes()).forEach(bytes -> keys.add(new String(bytes)));
            return keys;
        }
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    private User persistUser(String uid, String nickname, Role role) {
        User user = new User();
        user.setUid(uid);
        user.setPassword("x");
        user.setEmail(uid.toLowerCase() + "@test.local");
        user.setNickname(nickname);
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        return userRepository.save(user);
    }

    private void persistProfile(User user, String realName) {
        UserProfile profile = new UserProfile();
        profile.setUserId(user.getUid());
        profile.setUser(user);
        profile.setRealName(realName);
        profile.setMajor("计算机");
        entityManager.persist(profile);
    }

    private void persistTagFact(User user, Tag capability, int xp) {
        UserTagFact fact = new UserTagFact();
        fact.setUser(user);
        fact.setCapability(capability);
        fact.setSource(UserTagFact.SOURCE_SYSTEM_INFERRED);
        fact.setSelected(true);
        fact.setVerified(false);
        fact.setXp(xp);
        fact.setLevel(1);
        fact.setConfidence(0.9);
        fact.setLastEvidenceTime(LocalDateTime.now());
        userTagFactRepository.save(fact);
    }
}
