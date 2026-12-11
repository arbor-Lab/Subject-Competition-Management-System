package com.example.subject_competition_management_system.performance;

import com.example.subject_competition_management_system.dto.recommendation.TeammateRecommendationResponse;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.Tag;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.TeamRecruitment;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.entity.UserTagFact;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.TagRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserTagFactRepository;
import com.example.subject_competition_management_system.service.RecommendationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 固定样本下统计推荐链路的真实 SQL 执行条数。
 *
 * <p>样本规模固定为 40 名学生 + 3 名队员 + 5 个能力标签 + 1 个领域标签，
 * 通过 Hibernate {@link Statistics#getPrepareStatementCount()} 记录单次调用发出的
 * JDBC 预编译语句数。改造目标是让该数字与候选人数无关（常数级）。</p>
 */
@SpringBootTest(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.session_events.log_enabled=false"
})
class RecommendationQueryCountTest {

    private static final int STUDENT_COUNT = 40;
    private static final int TEACHER_COUNT = 20;
    private static final String ROLE_TEACHER = "ROLE_TEACHER";
    private static final String PREFIX = "Q";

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

    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long recruitmentId;

    @BeforeEach
    void setUp() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
        Role student = roleRepository.findAll().stream()
                .filter(r -> "ROLE_STUDENT".equals(r.getRoleCode()))
                .findFirst()
                .orElseGet(() -> {
                    Role r = new Role();
                    r.setRoleName("学生");
                    r.setRoleCode("ROLE_STUDENT");
                    r.setDescription("学生角色");
                    return roleRepository.save(r);
                });

        Tag domain = new Tag();
        domain.setCode(PREFIX + "-DOMAIN");
        domain.setNameZh("算法与编程");
        domain.setTagType(Tag.TYPE_DOMAIN);
        domain.setStatus(Tag.STATUS_ACTIVE);
        domain.setSortOrder(0);

        List<Tag> capabilities = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Tag capability = new Tag();
            capability.setCode(PREFIX + "-CAP-" + i);
            capability.setNameZh("技能" + i);
            capability.setTagType(Tag.TYPE_CAPABILITY);
            capability.setStatus(Tag.STATUS_ACTIVE);
            capability.setSortOrder(i);
            capabilities.add(capability);
        }
        List<Tag> savedCapabilities = new ArrayList<>(tagRepository.saveAll(capabilities));
        domain.setCapabilityTags(new LinkedHashSet<>(savedCapabilities));
        domain = tagRepository.save(domain);

        Competition competition = new Competition();
        competition.setTitle("压测用竞赛");
        competition.setCoverUrl("/cover.png");
        competition.setType("TEAM");
        competition.setLevel("national");
        competition.setHostUnit("测试学院");
        competition.setDescription("测试简介");
        competition.setRules("测试规则");
        competition.setStatus(Competition.STATUS_PUBLISHED);
        competition.setDomainTags(new LinkedHashSet<>(List.of(domain)));
        competition.setCreatedBy("Q000000001");
        LocalDateTime now = LocalDateTime.now();
        competition.setRegStartTime(now.minusDays(10));
        competition.setRegEndTime(now.plusDays(10));
        competition.setCompStartTime(now.plusDays(11));
        competition.setCompEndTime(now.plusDays(20));
        competition.setReviewStartTime(now.plusDays(21));
        competition.setReviewEndTime(now.plusDays(30));
        competition.setConclusionTime(now.plusDays(31));
        competition = competitionRepository.save(competition);

        Team team = new Team();
        team.setName("测试队");
        team.setCompetition(competition);
        team.setStatus(Team.STATUS_GATHERING);
        team.setIsRecruiting(true);
        team = teamRepository.save(team);

        // 3 名现有队员：触发"按队员查 profile + 标签"的循环
        for (int i = 0; i < 3; i++) {
            String uid = String.format("%sM%08d", PREFIX, i);
            User member = persistUser(uid, "队员" + i, student);
            persistProfile(member, "队员" + i);
            persistTagFact(member, savedCapabilities.get(i % savedCapabilities.size()), 200);
            TeamMember tm = new TeamMember();
            tm.setTeam(team);
            tm.setUser(member);
            tm.setRole("MEMBER");
            teamMemberRepository.save(tm);
        }

        TeamRecruitment recruitment = new TeamRecruitment();
        recruitment.setTeam(team);
        recruitment.setRequirementDesc("需要算法能力");
        recruitment.setStatus(1);
        recruitment.setRequiredCapabilityEntities(new HashSet<>(savedCapabilities.subList(0, Math.min(2, savedCapabilities.size()))));
        recruitmentId = recruitmentRepository.save(recruitment).getId();

        // 40 名候补学生
        for (int i = 0; i < STUDENT_COUNT; i++) {
            String uid = String.format("%sS%08d", PREFIX, i);
            User candidate = persistUser(uid, "候选" + i, student);
            persistProfile(candidate, "候选" + i);
            persistTagFact(candidate, savedCapabilities.get(i % savedCapabilities.size()), 300 + i);
            persistTagFact(candidate, savedCapabilities.get((i + 1) % savedCapabilities.size()), 150 + i);
        }

        // 20 名教师：覆盖教师推荐的候选池与评审领域批量加载
        createTeachers(0, TEACHER_COUNT);

            entityManager.flush();
            entityManager.clear();
        });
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

    private UserProfile persistProfile(User user, String realName) {
        UserProfile profile = new UserProfile();
        profile.setUserId(user.getUid());
        profile.setUser(user);
        profile.setRealName(realName);
        profile.setMajor("计算机科学与技术");
        profile.setGrade("2023");
        entityManager.persist(profile);
        return profile;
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

    /** 在当前事务内创建教师样本（含能力标签，部分带评审领域）。 */
    private void createTeachers(int fromIndex, int toIndex) {
        Role teacher = roleRepository.findAll().stream()
                .filter(r -> ROLE_TEACHER.equals(r.getRoleCode()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少 ROLE_TEACHER 种子数据"));
        List<Tag> capabilities = tagRepository.findAll().stream()
                .filter(t -> t.getCode() != null && t.getCode().startsWith(PREFIX + "-CAP-"))
                .sorted(java.util.Comparator.comparing(Tag::getCode))
                .toList();
        Tag domain = tagRepository.findAll().stream()
                .filter(t -> (PREFIX + "-DOMAIN").equals(t.getCode()))
                .findFirst()
                .orElseThrow();
        for (int i = fromIndex; i < toIndex; i++) {
            String uid = String.format("%sT%08d", PREFIX, i);
            User teacherUser = persistUser(uid, "教师" + i, teacher);
            UserProfile profile = persistProfile(teacherUser, "教师" + i);
            persistTagFact(teacherUser, capabilities.get(i % capabilities.size()), 260 + i);
            if (i % 2 == 0) {
                profile.setReviewDomains(new HashSet<>(Set.of(domain)));
            }
        }
    }

    private long measureAdvisors(String label) {
        Statistics stats = statistics();
        stats.clear();
        long startNs = System.nanoTime();
        var advisors = recommendationService.getRecommendedAdvisors(recruitmentId);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000;
        System.out.printf("[SQL-COUNT][advisors] label=%s statements=%d elapsed=%dms results=%d%n",
                label, stats.getPrepareStatementCount(), elapsedMs, advisors.size());
        assertFalse(advisors.isEmpty(), "教师样本应产生推荐结果");
        return stats.getPrepareStatementCount();
    }

    private long addTeachersAndMeasure() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            createTeachers(TEACHER_COUNT, TEACHER_COUNT * 2);
            entityManager.flush();
            entityManager.clear();
        });
        return measureAdvisors("40 teachers");
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    @Test
    void recommendQueriesScaleWithCandidates() {
        long statementsAt40 = measureTeammates("40 candidates");
        long statementsAt80 = addCandidatesAndMeasure();

        System.out.printf("[SQL-COUNT][growth] statements_40=%d statements_80=%d delta=%d%n",
                statementsAt40, statementsAt80, statementsAt80 - statementsAt40);
        assertTrue(statementsAt80 - statementsAt40 <= 10,
                "候选人数翻倍后 SQL 增量应接近常数（实测 delta=" + (statementsAt80 - statementsAt40) + "）");

        String studentUid = String.format("%sS%08d", PREFIX, 0);
        Statistics stats = statistics();
        stats.clear();

        long compStartNs = System.nanoTime();
        var competitions = recommendationService.getRecommendedCompetitions(studentUid);
        long compElapsedMs = (System.nanoTime() - compStartNs) / 1_000_000;

        System.out.printf("[SQL-COUNT][competitions] statements=%d elapsed=%dms results=%d%n",
                stats.getPrepareStatementCount(), compElapsedMs, competitions.size());
        assertFalse(competitions.isEmpty(), "固定样本应产生竞赛推荐");

        long advisors20 = measureAdvisors("20 teachers");
        long advisors40 = addTeachersAndMeasure();
        System.out.printf("[SQL-COUNT][growth-advisors] statements_20=%d statements_40=%d delta=%d%n",
                advisors20, advisors40, advisors40 - advisors20);
        assertTrue(advisors40 - advisors20 <= 10,
                "教师人数翻倍后 SQL 增量应接近常数（实测 delta=" + (advisors40 - advisors20) + "）");
    }

    private long measureTeammates(String label) {
        Statistics stats = statistics();
        stats.clear();
        long startNs = System.nanoTime();
        List<TeammateRecommendationResponse> result = recommendationService.getRecommendedTeammates(recruitmentId);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000;
        long statements = stats.getPrepareStatementCount();
        System.out.printf("[SQL-COUNT][teammates] label=%s statements=%d elapsed=%dms results=%d%n",
                label, statements, elapsedMs, result.size());
        assertFalse(result.isEmpty(), "固定样本应产生推荐结果");
        return statements;
    }

    /** 在同一份数据上再补 40 名候选人，验证 SQL 条数是否随候选人数线性增长。 */
    private long addCandidatesAndMeasure() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            List<Tag> capabilities = tagRepository.findAll().stream()
                    .filter(t -> t.getCode() != null && t.getCode().startsWith(PREFIX + "-CAP-"))
                    .sorted(java.util.Comparator.comparing(Tag::getCode))
                    .toList();
            Role student = roleRepository.findAll().stream()
                    .filter(r -> "ROLE_STUDENT".equals(r.getRoleCode()))
                    .findFirst()
                    .orElseThrow();
            for (int i = STUDENT_COUNT; i < STUDENT_COUNT * 2; i++) {
                String uid = String.format("%sS%08d", PREFIX, i);
                User candidate = persistUser(uid, "候选" + i, student);
                persistProfile(candidate, "候选" + i);
                persistTagFact(candidate, capabilities.get(i % capabilities.size()), 300 + i);
                persistTagFact(candidate, capabilities.get((i + 1) % capabilities.size()), 150 + i);
            }
            entityManager.flush();
            entityManager.clear();
        });
        return measureTeammates("80 candidates");
    }
}
