package com.example.subject_competition_management_system;

import com.example.subject_competition_management_system.config.RedisConfig;
import com.example.subject_competition_management_system.dto.request.LoginRequest;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyRequest;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyResponse;
import com.example.subject_competition_management_system.dto.tag.TagClassifyContextType;
import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Department;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.Tag;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.entity.UserTagFact;
import com.example.subject_competition_management_system.entity.Work;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.DepartmentRepository;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.TagRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserTagFactRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.example.subject_competition_management_system.service.LlmClient;
import com.example.subject_competition_management_system.service.TagAutoClassifyService;
import com.example.subject_competition_management_system.service.UnifiedTagService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TagAutoClassifyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private UserTagFactRepository userTagFactRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @Autowired
    private TagAutoClassifyService tagAutoClassifyService;

    @PersistenceContext
    private EntityManager entityManager;

    @MockitoBean
    private LlmClient llmClient;

    private static final String STUDENT_A_UID = "2024013001";
    private static final String STUDENT_B_UID = "2024013099";
    private static final String TEACHER_UID = "2000000099";
    private static final String DEPT_ADMIN_UID = "1000000099";

    private Department deptCs;
    private Department deptIe;
    private Competition competition;
    private Work work;

    @BeforeEach
    void setUp() {
        deptCs = new Department();
        deptCs.setName("计算机学院-集成测试");
        deptCs.setCode("CS_IT_TAG");
        deptCs.setCollege("计算机学院");
        deptCs = departmentRepository.save(deptCs);

        deptIe = new Department();
        deptIe.setName("信息工程学院-集成测试");
        deptIe.setCode("IE_IT_TAG");
        deptIe.setCollege("信息工程学院");
        deptIe = departmentRepository.save(deptIe);

        Tag mlCap = persistTag("MACHINE_LEARNING", "机器学习", Tag.TYPE_CAPABILITY, 100);
        Tag pythonCap = persistTag("PYTHON", "Python", Tag.TYPE_CAPABILITY, 110);
        Tag springCap = persistTag("SPRING_BOOT", "Spring Boot", Tag.TYPE_CAPABILITY, 120);
        Tag vueCap = persistTag("VUE3", "Vue3", Tag.TYPE_CAPABILITY, 130);

        Tag aiDomain = persistTag("AI_LLM_APPLICATION", "智能应用", Tag.TYPE_DOMAIN, 10);
        aiDomain.setCapabilityTags(new LinkedHashSet<>(List.of(mlCap, pythonCap)));
        aiDomain = tagRepository.save(aiDomain);

        Tag swDomain = persistTag("FULLSTACK_ENGINEERING", "软件开发", Tag.TYPE_DOMAIN, 20);
        swDomain.setCapabilityTags(new LinkedHashSet<>(List.of(springCap, vueCap)));
        swDomain = tagRepository.save(swDomain);

        User studentA = userRepository.findByUid(STUDENT_A_UID).orElseThrow();
        UserProfile studentAProfile = userProfileRepository.findByUserId(STUDENT_A_UID).orElseThrow();
        studentAProfile.setDepartment(deptCs);
        userProfileRepository.save(studentAProfile);

        persistUserWithProfile(STUDENT_B_UID, "跨院学生", "ROLE_STUDENT", deptIe);
        persistUserWithProfile(TEACHER_UID, "指导教师", "ROLE_TEACHER", deptCs);
        persistUserWithProfile(DEPT_ADMIN_UID, "院系管理员", "ROLE_DEPT_ADMIN", deptCs);

        competition = new Competition();
        competition.setTitle("全栈与智能协同创新赛");
        competition.setCoverUrl("/cover.png");
        competition.setType("学科竞赛");
        competition.setLevel("校级");
        competition.setHostUnit("计算机学院");
        competition.setDescription("结合后端架构与大模型应用的综合创新竞赛");
        competition.setRules("原创作品提交");
        competition.setStatus(Competition.STATUS_REGISTRATION);
        competition.setCreatedBy(TEACHER_UID);
        competition.setDepartment(deptCs);
        LocalDateTime now = LocalDateTime.now();
        competition.setRegStartTime(now.minusDays(1));
        competition.setRegEndTime(now.plusDays(10));
        competition.setCompStartTime(now.plusDays(11));
        competition.setCompEndTime(now.plusDays(20));
        competition.setReviewStartTime(now.plusDays(21));
        competition.setReviewEndTime(now.plusDays(25));
        competition.setConclusionTime(now.plusDays(30));
        competition.setDomainTags(new LinkedHashSet<>(List.of(swDomain)));
        competition = competitionRepository.save(competition);

        Team team = new Team();
        team.setName("标签集成测试队");
        team.setCompetition(competition);
        team.setStatus(Team.STATUS_GATHERING);
        team.setIsRecruiting(true);
        team = teamRepository.save(team);

        TeamMember captainMember = new TeamMember();
        captainMember.setTeam(team);
        captainMember.setUser(studentA);
        captainMember.setRole("CAPTAIN");
        teamMemberRepository.save(captainMember);

        work = new Work();
        work.setTeam(team);
        work.setTitle("智能问答作品");
        work.setDescription("基于 Python 与机器学习的校园竞赛智能助手");
        work.setFileUrl("/files/work-demo.zip");
        work.setStatus("SUBMITTED");
        work = workRepository.save(work);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void userProfilePreviewAndApplyPersistIdempotentlyAndAppearInUnifiedProfile() throws Exception {
        String studentToken = loginAndGetToken(STUDENT_A_UID);

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        """
                        {
                          "domainCode": "AI_LLM_APPLICATION",
                          "capabilityCodes": ["MACHINE_LEARNING", "PYTHON"],
                          "confidence": 0.88,
                          "reason": "简介明确体现机器学习与 Python 实战经验"
                        }
                        """,
                        "deepseek-chat"
                ));

        // 1. 预览接口不落库
        mockMvc.perform(post("/api/tags/auto-classify")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python 与机器学习模型微调，做过大模型问答系统",
                                  "contextType": "USER_PROFILE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domainCode").value("AI_LLM_APPLICATION"))
                .andExpect(jsonPath("$.capabilityCodes[0]").value("MACHINE_LEARNING"))
                .andExpect(jsonPath("$.capabilityCodes[1]").value("PYTHON"))
                .andExpect(jsonPath("$.confidence").value(0.88))
                .andExpect(jsonPath("$.decision").value("AUTO_APPLY"))
                .andExpect(jsonPath("$.degraded").value(false));

        assertTrue(findAiAutoFacts(STUDENT_A_UID).isEmpty(), "仅预览不应写入 user_tag_facts");

        // 2. 首次 apply 真实落库
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python 与机器学习模型微调，做过大模型问答系统",
                                  "contextType": "USER_PROFILE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.source").value(UserTagFact.SOURCE_AI_AUTO))
                .andExpect(jsonPath("$.targetId").value(STUDENT_A_UID));

        entityManager.flush();
        entityManager.clear();

        List<UserTagFact> firstFacts = findAiAutoFacts(STUDENT_A_UID);
        assertEquals(2, firstFacts.size());
        assertTrue(firstFacts.stream().allMatch(f -> Double.valueOf(0.88).equals(f.getConfidence())));
        assertTrue(firstFacts.stream().allMatch(f -> "AI_LLM_APPLICATION".equals(f.getEvidenceId())));

        // 3. 再次 apply 幂等更新置信度，不产生重复记录
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        """
                        {
                          "domainCode": "AI_LLM_APPLICATION",
                          "capabilityCodes": ["MACHINE_LEARNING", "PYTHON"],
                          "confidence": 0.94,
                          "reason": "更新后的更高置信度结果"
                        }
                        """,
                        "deepseek-chat"
                ));

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python 与机器学习模型微调，获得校级一等奖",
                                  "contextType": "USER_PROFILE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.confidence").value(0.94));

        entityManager.flush();
        entityManager.clear();

        List<UserTagFact> secondFacts = findAiAutoFacts(STUDENT_A_UID);
        assertEquals(2, secondFacts.size(), "重复 apply 应幂等更新而非重复插入");
        assertTrue(secondFacts.stream().allMatch(f -> Double.valueOf(0.94).equals(f.getConfidence())));

        // 4. UnifiedTagService 回读应进入推荐能力列表
        UserTagProfileDto profileDto = unifiedTagService.getUserTagProfile(STUDENT_A_UID);
        Set<String> recommendedCodes = profileDto.getRecommendedCapabilities().stream()
                .map(tag -> tag.getCode())
                .collect(Collectors.toSet());
        assertTrue(recommendedCodes.contains("MACHINE_LEARNING"));
        assertTrue(recommendedCodes.contains("PYTHON"));
    }

    @Test
    void userProfilePendingConfirmAndDegradedBehaveSafelyWithoutAccidentalPersistence() throws Exception {
        String studentToken = loginAndGetToken(STUDENT_A_UID);

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        """
                        {
                          "domainCode": "AI_LLM_APPLICATION",
                          "capabilityCodes": ["PYTHON"],
                          "confidence": 0.62,
                          "reason": "文本简短，需人工确认"
                        }
                        """,
                        "deepseek-chat"
                ));

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "写过一些 Python 脚本",
                                  "contextType": "USER_PROFILE",
                                  "confirmed": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("PENDING_CONFIRM"))
                .andExpect(jsonPath("$.applied").value(false));

        assertTrue(findAiAutoFacts(STUDENT_A_UID).isEmpty());

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "写过一些 Python 脚本",
                                  "contextType": "USER_PROFILE",
                                  "confirmed": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("PENDING_CONFIRM"))
                .andExpect(jsonPath("$.applied").value(true));

        entityManager.flush();
        entityManager.clear();
        assertEquals(1, findAiAutoFacts(STUDENT_A_UID).size());

        // 降级场景返回 degraded=true 且 applied=false
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.fallback("当前仅启用规则助理"));

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "模型关闭时降级测试",
                                  "contextType": "USER_PROFILE",
                                  "confirmed": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.degraded").value(true))
                .andExpect(jsonPath("$.applied").value(false));
    }

    @Test
    void crossUserAndCrossDepartmentApplyReturn403WhileSameDeptAdminSucceeds() throws Exception {
        String studentAToken = loginAndGetToken(STUDENT_A_UID);
        String deptAdminToken = loginAndGetToken(DEPT_ADMIN_UID);

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        """
                        {
                          "domainCode": "AI_LLM_APPLICATION",
                          "capabilityCodes": ["PYTHON"],
                          "confidence": 0.90,
                          "reason": "高置信度归类"
                        }
                        """,
                        "deepseek-chat"
                ));

        // 学生修改他人画像 -> 403
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "尝试修改他人画像",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "%s"
                                }
                                """.formatted(STUDENT_B_UID)))
                .andExpect(status().isForbidden());

        // 院系管理员修改跨学院学生画像 -> 403
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + deptAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "跨学院修改测试",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "%s"
                                }
                                """.formatted(STUDENT_B_UID)))
                .andExpect(status().isForbidden());

        // 院系管理员修改本学院学生画像 -> 200
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + deptAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "本学院学生机器学习经历",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "%s"
                                }
                                """.formatted(STUDENT_A_UID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.targetId").value(STUDENT_A_UID));
    }

    @Test
    void competitionApplyMergesDomainsAndRejectsStudentWith403() throws Exception {
        String studentToken = loginAndGetToken(STUDENT_A_UID);
        String teacherToken = loginAndGetToken(TEACHER_UID);

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        """
                        {
                          "domainCode": "AI_LLM_APPLICATION",
                          "capabilityCodes": ["MACHINE_LEARNING"],
                          "confidence": 0.91,
                          "reason": "竞赛聚焦大模型应用"
                        }
                        """,
                        "deepseek-chat"
                ));

        // 学生无权给竞赛打标 -> 403
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "大模型智能体竞赛",
                                  "contextType": "COMPETITION",
                                  "targetId": "%d"
                                }
                                """.formatted(competition.getId())))
                .andExpect(status().isForbidden());

        // 教师允许落库，且追加合并既有领域
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "大模型智能体竞赛",
                                  "contextType": "COMPETITION",
                                  "targetId": "%d"
                                }
                                """.formatted(competition.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.source").value(UserTagFact.SOURCE_AI_AUTO));

        entityManager.flush();
        entityManager.clear();

        Competition reloaded = competitionRepository.findById(competition.getId()).orElseThrow();
        Set<String> domainCodes = reloaded.getDomainTags().stream().map(Tag::getCode).collect(Collectors.toSet());
        Set<String> capabilityCodes = reloaded.getCapabilityTags().stream().map(Tag::getCode).collect(Collectors.toSet());
        assertEquals(Set.of("FULLSTACK_ENGINEERING", "AI_LLM_APPLICATION"), domainCodes);
        assertEquals(Set.of("MACHINE_LEARNING"), capabilityCodes);
        assertEquals(UserTagFact.SOURCE_AI_AUTO, reloaded.getTagSource());
        assertEquals(0.91, reloaded.getTagConfidence());
    }

    @Test
    void workApplyPersistsForTeamCaptainAndRejectsNonMemberWith403() throws Exception {
        String captainToken = loginAndGetToken(STUDENT_A_UID);
        String outsiderToken = loginAndGetToken(STUDENT_B_UID);

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        """
                        {
                          "domainCode": "AI_LLM_APPLICATION",
                          "capabilityCodes": ["PYTHON"],
                          "confidence": 0.87,
                          "reason": "作品使用 Python 实现大模型问答"
                        }
                        """,
                        "deepseek-chat"
                ));

        // 非队伍成员 -> 403
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "Python 智能问答作品",
                                  "contextType": "WORK",
                                  "targetId": "%d"
                                }
                                """.formatted(work.getId())))
                .andExpect(status().isForbidden());

        // 队长落库成功 -> 200
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .header("Authorization", "Bearer " + captainToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "Python 智能问答作品",
                                  "contextType": "WORK",
                                  "targetId": "%d"
                                }
                                """.formatted(work.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.source").value(UserTagFact.SOURCE_AI_AUTO));

        entityManager.flush();
        entityManager.clear();

        Work reloaded = workRepository.findById(work.getId()).orElseThrow();
        assertNotNull(reloaded.getDomainTag());
        assertEquals("AI_LLM_APPLICATION", reloaded.getDomainTag().getCode());
        assertEquals(Set.of("PYTHON"), reloaded.getCapabilityTags().stream().map(Tag::getCode).collect(Collectors.toSet()));
        assertEquals(UserTagFact.SOURCE_AI_AUTO, reloaded.getTagSource());
        assertEquals(0.87, reloaded.getTagConfidence());
    }

    @Test
    void cacheEvictionRunsOnlyWhenAppliedAndUnifiedTagServiceDeclaresRecommendationEviction() throws Exception {
        ConcurrentMapCacheManager testCacheManager = new ConcurrentMapCacheManager(
                RedisConfig.CACHE_COMPETITIONS,
                RedisConfig.CACHE_ACTIVE_COMPETITIONS,
                RedisConfig.CACHE_REC_TEAMMATES,
                RedisConfig.CACHE_REC_ADVISORS,
                RedisConfig.CACHE_REC_COMPETITIONS
        );
        tagAutoClassifyService.setCacheManager(testCacheManager);
        try {
            seedSentinelCaches(testCacheManager);

            // 低置信度未落库 -> 不清缓存
            when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                    .thenReturn(LlmClient.CompletionResult.success(
                            """
                            {
                              "domainCode": "AI_LLM_APPLICATION",
                              "capabilityCodes": ["PYTHON"],
                              "confidence": 0.30,
                              "reason": "低置信度"
                            }
                            """,
                            "deepseek-chat"
                    ));

            TagAutoClassifyApplyRequest ignoredReq = new TagAutoClassifyApplyRequest();
            ignoredReq.setText("模糊描述");
            ignoredReq.setContextType(TagClassifyContextType.USER_PROFILE);
            TagAutoClassifyApplyResponse ignoredRes = tagAutoClassifyService.classifyAndApply(
                    ignoredReq,
                    TagAutoClassifyService.OperatorContext.of(STUDENT_A_UID, Set.of("ROLE_STUDENT"), deptCs.getId())
            );
            assertFalse(ignoredRes.isApplied());
            assertNotNull(getSentinel(testCacheManager, RedisConfig.CACHE_REC_TEAMMATES));
            assertNotNull(getSentinel(testCacheManager, RedisConfig.CACHE_COMPETITIONS));

            // USER_PROFILE 成功落库 -> 清理推荐缓存，保留竞赛列表缓存
            when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                    .thenReturn(LlmClient.CompletionResult.success(
                            """
                            {
                              "domainCode": "AI_LLM_APPLICATION",
                              "capabilityCodes": ["PYTHON"],
                              "confidence": 0.90,
                              "reason": "高置信度"
                            }
                            """,
                            "deepseek-chat"
                    ));
            TagAutoClassifyApplyRequest userReq = new TagAutoClassifyApplyRequest();
            userReq.setText("熟悉 Python 深度学习");
            userReq.setContextType(TagClassifyContextType.USER_PROFILE);
            TagAutoClassifyApplyResponse userRes = tagAutoClassifyService.classifyAndApply(
                    userReq,
                    TagAutoClassifyService.OperatorContext.of(STUDENT_A_UID, Set.of("ROLE_STUDENT"), deptCs.getId())
            );
            assertTrue(userRes.isApplied());
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_REC_TEAMMATES));
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_REC_ADVISORS));
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_REC_COMPETITIONS));
            assertNotNull(getSentinel(testCacheManager, RedisConfig.CACHE_COMPETITIONS));

            // COMPETITION 成功落库 -> 清理竞赛与推荐缓存
            seedSentinelCaches(testCacheManager);
            TagAutoClassifyApplyRequest compReq = new TagAutoClassifyApplyRequest();
            compReq.setText("大模型创新赛");
            compReq.setContextType(TagClassifyContextType.COMPETITION);
            compReq.setTargetId(String.valueOf(competition.getId()));
            TagAutoClassifyApplyResponse compRes = tagAutoClassifyService.classifyAndApply(
                    compReq,
                    TagAutoClassifyService.OperatorContext.of(TEACHER_UID, Set.of("ROLE_TEACHER"), deptCs.getId())
            );
            assertTrue(compRes.isApplied());
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_COMPETITIONS));
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_ACTIVE_COMPETITIONS));
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_REC_COMPETITIONS));
            assertNull(getSentinel(testCacheManager, RedisConfig.CACHE_REC_ADVISORS));
        } finally {
            tagAutoClassifyService.setCacheManager(null);
        }

        // 验证 UnifiedTagService.updateProfileTags 声明了推荐缓存清理注解
        Method updateMethod = UnifiedTagService.class.getMethod(
                "updateProfileTags",
                String.class,
                com.example.subject_competition_management_system.dto.tag.ProfileTagsUpdateRequest.class
        );
        Caching caching = updateMethod.getAnnotation(Caching.class);
        assertNotNull(caching, "UnifiedTagService.updateProfileTags 应声明 @Caching 缓存失效");
        Set<String> evictedCaches = Arrays.stream(caching.evict())
                .map(CacheEvict::cacheNames)
                .flatMap(Arrays::stream)
                .collect(Collectors.toSet());
        assertTrue(evictedCaches.contains(RedisConfig.CACHE_REC_TEAMMATES));
        assertTrue(evictedCaches.contains(RedisConfig.CACHE_REC_ADVISORS));
        assertTrue(evictedCaches.contains(RedisConfig.CACHE_REC_COMPETITIONS));
    }

    private void seedSentinelCaches(ConcurrentMapCacheManager manager) {
        for (String name : List.of(
                RedisConfig.CACHE_COMPETITIONS,
                RedisConfig.CACHE_ACTIVE_COMPETITIONS,
                RedisConfig.CACHE_REC_TEAMMATES,
                RedisConfig.CACHE_REC_ADVISORS,
                RedisConfig.CACHE_REC_COMPETITIONS
        )) {
            Cache cache = manager.getCache(name);
            assertNotNull(cache);
            cache.put("k", "v");
        }
    }

    private Object getSentinel(ConcurrentMapCacheManager manager, String cacheName) {
        Cache cache = manager.getCache(cacheName);
        return cache != null ? cache.get("k") : null;
    }

    private List<UserTagFact> findAiAutoFacts(String uid) {
        return userTagFactRepository.findByUserUid(uid).stream()
                .filter(f -> UserTagFact.SOURCE_AI_AUTO.equals(f.getSource()))
                .toList();
    }

    private Tag persistTag(String code, String nameZh, String type, int sortOrder) {
        Tag tag = new Tag();
        tag.setCode(code);
        tag.setNameZh(nameZh);
        tag.setTagType(type);
        tag.setStatus(Tag.STATUS_ACTIVE);
        tag.setSortOrder(sortOrder);
        return tagRepository.save(tag);
    }

    private User persistUserWithProfile(String uid, String name, String roleCode, Department department) {
        Role role = roleRepository.findAll().stream()
                .filter(r -> roleCode.equals(r.getRoleCode()))
                .findFirst()
                .orElseThrow();

        User user = new User();
        user.setUid(uid);
        user.setPassword(passwordEncoder.encode("123456"));
        user.setEmail(uid + "@it.local");
        user.setNickname(name);
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        user = userRepository.save(user);

        UserProfile profile = new UserProfile();
        profile.setUserId(uid);
        profile.setUser(user);
        profile.setRealName(name);
        profile.setDepartment(department);
        profile.setMajor("软件工程");
        entityManager.persist(profile);
        return user;
    }

    private String loginAndGetToken(String uid) throws Exception {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUid(uid);
        loginRequest.setPassword("123456");

        MvcResult result = mockMvc.perform(post("/api/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
    }
}
