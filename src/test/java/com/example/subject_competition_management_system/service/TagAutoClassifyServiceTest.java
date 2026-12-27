package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.TagAutoClassifyProperties;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyRequest;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyResponse;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyResponse;
import com.example.subject_competition_management_system.dto.tag.TagClassifyContextType;
import com.example.subject_competition_management_system.dto.tag.TagClassifyDecision;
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
import com.example.subject_competition_management_system.exception.ResourceNotFoundException;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.TagRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserTagFactRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.access.AccessDeniedException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TagAutoClassifyServiceTest {

    @Mock
    private TagRepository tagRepository;
    @Mock
    private LlmClient llmClient;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserTagFactRepository userTagFactRepository;
    @Mock
    private CompetitionRepository competitionRepository;
    @Mock
    private WorkRepository workRepository;
    @Mock
    private TeamMemberRepository teamMemberRepository;

    private TagAutoClassifyProperties properties;
    private TagAutoClassifyService service;

    private Tag aiDomain;
    private Tag softwareDomain;
    private Tag mlCap;
    private Tag pythonCap;
    private Tag springBootCap;
    private Tag vueCap;
    private Tag inactiveCap;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        properties = new TagAutoClassifyProperties();
        properties.setModel("deepseek-chat");
        properties.setTemperature(0.1);
        properties.setAutoApplyThreshold(0.75);
        properties.setConfirmThreshold(0.5);

        service = new TagAutoClassifyService(
                tagRepository,
                llmClient,
                new ObjectMapper(),
                properties,
                userRepository,
                userTagFactRepository,
                competitionRepository,
                workRepository,
                teamMemberRepository
        );

        mlCap = createTag(3L, "MACHINE_LEARNING", "机器学习", Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE);
        pythonCap = createTag(9L, "PYTHON", "Python", Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE);
        springBootCap = createTag(5L, "SPRING_BOOT", "Spring Boot", Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE);
        vueCap = createTag(4L, "VUE3", "Vue3", Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE);
        inactiveCap = createTag(99L, "LEGACY_SKILL", "停用技能", Tag.TYPE_CAPABILITY, Tag.STATUS_INACTIVE);

        aiDomain = createTag(1L, "AI_LLM_APPLICATION", "智能应用", Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE);
        aiDomain.setCapabilityTags(new LinkedHashSet<>(List.of(mlCap, pythonCap, inactiveCap)));

        softwareDomain = createTag(2L, "FULLSTACK_ENGINEERING", "软件开发", Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE);
        softwareDomain.setCapabilityTags(new LinkedHashSet<>(List.of(springBootCap, vueCap)));

        when(tagRepository.findActiveByTagTypeWithCapabilities(Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE))
                .thenReturn(List.of(aiDomain, softwareDomain));
        when(tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE))
                .thenReturn(List.of(mlCap, pythonCap, springBootCap, vueCap));
    }

    @Test
    void classifyReturnsAutoApplyResultAndCallsLlmWithJsonModeAndLowTemperature() {
        String llmJson = """
                {
                  "domainCode": "AI_LLM_APPLICATION",
                  "capabilityCodes": ["MACHINE_LEARNING", "PYTHON"],
                  "confidence": 0.88,
                  "reason": "内容涉及 Python 与机器学习模型训练，属于智能应用领域"
                }
                """;
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(llmJson, "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify(
                "基于深度学习与 Python 的校园智能问答模型竞赛",
                TagClassifyContextType.COMPETITION
        );

        assertEquals("AI_LLM_APPLICATION", response.getDomainCode());
        assertEquals(List.of("MACHINE_LEARNING", "PYTHON"), response.getCapabilityCodes());
        assertEquals(0.88, response.getConfidence(), 1e-6);
        assertEquals("内容涉及 Python 与机器学习模型训练，属于智能应用领域", response.getReason());
        assertEquals(TagClassifyDecision.AUTO_APPLY, response.getDecision());
        assertFalse(response.isDegraded());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LlmClient.PromptMessage>> messagesCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<LlmClient.CompletionOptions> optionsCaptor = ArgumentCaptor.forClass(LlmClient.CompletionOptions.class);
        verify(llmClient).complete(messagesCaptor.capture(), optionsCaptor.capture());

        LlmClient.CompletionOptions usedOptions = optionsCaptor.getValue();
        assertEquals("deepseek-chat", usedOptions.model());
        assertEquals(0.1, usedOptions.temperature());
        assertTrue(Boolean.TRUE.equals(usedOptions.jsonOutput()));

        String promptText = messagesCaptor.getValue().stream()
                .map(LlmClient.PromptMessage::content)
                .reduce("", (a, b) -> a + "\n" + b);
        assertTrue(promptText.contains("AI_LLM_APPLICATION"));
        assertTrue(promptText.contains("FULLSTACK_ENGINEERING"));
        assertTrue(promptText.contains("MACHINE_LEARNING"));
        assertFalse(promptText.contains("LEGACY_SKILL"));
        assertTrue(promptText.contains("COMPETITION"));
    }

    @Test
    void classifyReturnsPendingConfirmForMediumConfidence() {
        String llmJson = """
                {
                  "domainCode": "FULLSTACK_ENGINEERING",
                  "capabilityCodes": ["SPRING_BOOT"],
                  "confidence": 0.62,
                  "reason": "提及后端开发但描述较简略"
                }
                """;
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(llmJson, "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify("开发一个服务端模块", TagClassifyContextType.WORK);

        assertEquals("FULLSTACK_ENGINEERING", response.getDomainCode());
        assertEquals(List.of("SPRING_BOOT"), response.getCapabilityCodes());
        assertEquals(0.62, response.getConfidence(), 1e-6);
        assertEquals(TagClassifyDecision.PENDING_CONFIRM, response.getDecision());
        assertFalse(response.isDegraded());
    }

    @Test
    void classifyReturnsIgnoredForLowConfidence() {
        String llmJson = """
                {
                  "domainCode": "AI_LLM_APPLICATION",
                  "capabilityCodes": ["PYTHON"],
                  "confidence": 0.32,
                  "reason": "文本过于模糊，难以准确归类"
                }
                """;
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(llmJson, "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify("参加校内活动", TagClassifyContextType.USER_PROFILE);

        assertEquals("AI_LLM_APPLICATION", response.getDomainCode());
        assertEquals(0.32, response.getConfidence(), 1e-6);
        assertEquals(TagClassifyDecision.IGNORED, response.getDecision());
        assertFalse(response.isDegraded());
    }

    @Test
    void classifyRespectsConfiguredConfidenceThresholds() {
        properties.setAutoApplyThreshold(0.90);
        properties.setConfirmThreshold(0.60);

        String llmJson = """
                {
                  "domainCode": "AI_LLM_APPLICATION",
                  "capabilityCodes": ["PYTHON"],
                  "confidence": 0.80,
                  "reason": "较高相关度"
                }
                """;
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(llmJson, "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify("Python 算法实现", TagClassifyContextType.WORK);

        assertEquals(TagClassifyDecision.PENDING_CONFIRM, response.getDecision());
    }

    @Test
    void classifyDegradesToEmptyResultWhenJsonParsingFails() {
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success("{broken json response", "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify("人工智能竞赛项目", TagClassifyContextType.COMPETITION);

        assertNull(response.getDomainCode());
        assertTrue(response.getCapabilityCodes().isEmpty());
        assertEquals(0.0, response.getConfidence(), 1e-6);
        assertEquals(TagClassifyDecision.IGNORED, response.getDecision());
        assertTrue(response.isDegraded());
    }

    @Test
    void classifyDegradesToEmptyResultWhenLlmUnavailableOrThrows() {
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.fallback("模型暂时不可用"));

        TagAutoClassifyResponse fallbackResponse = service.classify("人工智能竞赛项目", TagClassifyContextType.WORK);
        assertNull(fallbackResponse.getDomainCode());
        assertTrue(fallbackResponse.getCapabilityCodes().isEmpty());
        assertEquals(0.0, fallbackResponse.getConfidence(), 1e-6);
        assertEquals(TagClassifyDecision.IGNORED, fallbackResponse.getDecision());
        assertTrue(fallbackResponse.isDegraded());

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenThrow(new RuntimeException("network timeout"));

        TagAutoClassifyResponse exceptionResponse = service.classify("人工智能竞赛项目", TagClassifyContextType.WORK);
        assertNull(exceptionResponse.getDomainCode());
        assertTrue(exceptionResponse.getCapabilityCodes().isEmpty());
        assertEquals(0.0, exceptionResponse.getConfidence(), 1e-6);
        assertEquals(TagClassifyDecision.IGNORED, exceptionResponse.getDecision());
        assertTrue(exceptionResponse.isDegraded());
    }

    @Test
    void classifyFiltersOutOfDomainAndUnknownAndInactiveCapabilities() {
        String llmJson = """
                {
                  "domainCode": "AI_LLM_APPLICATION",
                  "capabilityCodes": [
                    "MACHINE_LEARNING",
                    "SPRING_BOOT",
                    "HALLUCINATED_TAG",
                    "LEGACY_SKILL",
                    "PYTHON",
                    "MACHINE_LEARNING"
                  ],
                  "confidence": 0.91,
                  "reason": "智能应用与部分跨领域技术"
                }
                """;
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(llmJson, "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify(
                "用 Python 训练机器学习模型，并用 Spring Boot 提供接口",
                TagClassifyContextType.WORK
        );

        assertEquals("AI_LLM_APPLICATION", response.getDomainCode());
        assertEquals(List.of("MACHINE_LEARNING", "PYTHON"), response.getCapabilityCodes());
        assertEquals(TagClassifyDecision.AUTO_APPLY, response.getDecision());
        assertFalse(response.isDegraded());
    }

    @Test
    void classifyDegradesToEmptyResultWhenDomainIsHallucinated() {
        String llmJson = """
                {
                  "domainCode": "INVENTED_DOMAIN",
                  "capabilityCodes": ["PYTHON"],
                  "confidence": 0.95,
                  "reason": "自创领域"
                }
                """;
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(llmJson, "deepseek-chat"));

        TagAutoClassifyResponse response = service.classify("测试自创领域拦截", TagClassifyContextType.COMPETITION);

        assertNull(response.getDomainCode());
        assertTrue(response.getCapabilityCodes().isEmpty());
        assertEquals(0.0, response.getConfidence(), 1e-6);
        assertEquals(TagClassifyDecision.IGNORED, response.getDecision());
        assertTrue(response.isDegraded());
    }

    @Test
    void applyPersistsUserProfileCapabilitiesWithAiAutoSourceAndConfidenceWhenHighConfidence() {
        User user = new User();
        user.setUid("2024013001");
        when(userRepository.findByUid("2024013001")).thenReturn(Optional.of(user));
        when(userTagFactRepository.findByUserUidAndCapabilityIdAndSource(eq("2024013001"), any(), eq(UserTagFact.SOURCE_AI_AUTO)))
                .thenReturn(Optional.empty());
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"MACHINE_LEARNING\",\"PYTHON\"],\"confidence\":0.86,\"reason\":\"擅长机器学习与Python\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest request = new TagAutoClassifyApplyRequest();
        request.setText("熟悉 Python 深度学习与机器学习模型训练");
        request.setContextType(TagClassifyContextType.USER_PROFILE);
        request.setTargetId("2024013001");

        TagAutoClassifyApplyResponse response = service.classifyAndApply(request, studentOp("2024013001"));

        assertTrue(response.isApplied());
        assertEquals(UserTagFact.SOURCE_AI_AUTO, response.getSource());
        assertEquals("2024013001", response.getTargetId());
        assertEquals(TagClassifyDecision.AUTO_APPLY, response.getDecision());

        ArgumentCaptor<UserTagFact> captor = ArgumentCaptor.forClass(UserTagFact.class);
        verify(userTagFactRepository, times(2)).save(captor.capture());
        List<UserTagFact> savedFacts = captor.getAllValues();
        assertTrue(savedFacts.stream().allMatch(f -> UserTagFact.SOURCE_AI_AUTO.equals(f.getSource())));
        assertTrue(savedFacts.stream().allMatch(f -> Math.abs(f.getConfidence() - 0.86) < 1e-6));
        assertEquals(Set.of("MACHINE_LEARNING", "PYTHON"),
                Set.of(savedFacts.get(0).getCapability().getCode(), savedFacts.get(1).getCapability().getCode()));
    }

    @Test
    void applyUserProfileReturnsAppliedFalseWhenNoValidCapabilityTagsExist() {
        User user = new User();
        user.setUid("2024013001");
        when(userRepository.findByUid("2024013001")).thenReturn(Optional.of(user));
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"SPRING_BOOT\"],\"confidence\":0.90,\"reason\":\"跨域技能将被过滤\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest request = new TagAutoClassifyApplyRequest();
        request.setText("泛泛介绍");
        request.setContextType(TagClassifyContextType.USER_PROFILE);

        TagAutoClassifyApplyResponse response = service.classifyAndApply(request, studentOp("2024013001"));

        assertFalse(response.isApplied());
        assertNull(response.getSource());
        assertEquals("2024013001", response.getTargetId());
        verify(userTagFactRepository, never()).save(any());
    }

    @Test
    void applyRejectsStudentModifyingOtherUsersProfileAndReturns404ForMissingUser() {
        TagAutoClassifyApplyRequest otherProfileReq = new TagAutoClassifyApplyRequest();
        otherProfileReq.setText("熟悉 Python");
        otherProfileReq.setContextType(TagClassifyContextType.USER_PROFILE);
        otherProfileReq.setTargetId("2024013002");

        assertThrows(AccessDeniedException.class,
                () -> service.classifyAndApply(otherProfileReq, studentOp("2024013001")));
        verify(llmClient, never()).complete(anyList(), any());

        when(userRepository.findByUid("2024099999")).thenReturn(Optional.empty());
        TagAutoClassifyApplyRequest missingUserReq = new TagAutoClassifyApplyRequest();
        missingUserReq.setText("熟悉 Python");
        missingUserReq.setContextType(TagClassifyContextType.USER_PROFILE);
        missingUserReq.setTargetId("2024099999");

        assertThrows(ResourceNotFoundException.class,
                () -> service.classifyAndApply(missingUserReq, adminOp("1000000001")));
        verify(llmClient, never()).complete(anyList(), any());
    }

    @Test
    void applyUserProfileEnforcesDeptAdminDepartmentAndRoleBoundaries() {
        User sameDeptStudent = createUserWithDeptAndRole("2024013011", 1L, "ROLE_STUDENT");
        User otherDeptStudent = createUserWithDeptAndRole("2024013012", 2L, "ROLE_STUDENT");
        User noProfileUser = new User();
        noProfileUser.setUid("2024013013");
        User noDeptUser = createUserWithDeptAndRole("2024013014", null, "ROLE_STUDENT");
        User sameDeptSuperAdmin = createUserWithDeptAndRole("1000000001", 1L, "ROLE_ADMIN");
        User deptAdminSelf = createUserWithDeptAndRole("1000000010", 1L, "ROLE_DEPT_ADMIN");

        when(userRepository.findByUid("2024013011")).thenReturn(Optional.of(sameDeptStudent));
        when(userRepository.findByUid("2024013012")).thenReturn(Optional.of(otherDeptStudent));
        when(userRepository.findByUid("2024013013")).thenReturn(Optional.of(noProfileUser));
        when(userRepository.findByUid("2024013014")).thenReturn(Optional.of(noDeptUser));
        when(userRepository.findByUid("1000000001")).thenReturn(Optional.of(sameDeptSuperAdmin));
        when(userRepository.findByUid("1000000010")).thenReturn(Optional.of(deptAdminSelf));
        when(userTagFactRepository.findByUserUidAndCapabilityIdAndSource(any(), any(), eq(UserTagFact.SOURCE_AI_AUTO)))
                .thenReturn(Optional.empty());
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"PYTHON\"],\"confidence\":0.88,\"reason\":\"擅长Python\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyService.OperatorContext deptAdmin = deptAdminOp("1000000010", 1L);

        // 1. 跨院系学生 -> 403 且不触发 LLM
        TagAutoClassifyApplyRequest otherDeptReq = userProfileReq("2024013012");
        assertThrows(AccessDeniedException.class, () -> service.classifyAndApply(otherDeptReq, deptAdmin));

        // 2. 目标无档案或无院系 -> 403 且不触发 LLM
        TagAutoClassifyApplyRequest noProfileReq = userProfileReq("2024013013");
        assertThrows(AccessDeniedException.class, () -> service.classifyAndApply(noProfileReq, deptAdmin));
        TagAutoClassifyApplyRequest noDeptReq = userProfileReq("2024013014");
        assertThrows(AccessDeniedException.class, () -> service.classifyAndApply(noDeptReq, deptAdmin));

        // 3. 目标为 ROLE_ADMIN（即使同院系） -> 403 且不触发 LLM
        TagAutoClassifyApplyRequest superAdminReq = userProfileReq("1000000001");
        assertThrows(AccessDeniedException.class, () -> service.classifyAndApply(superAdminReq, deptAdmin));

        // 4. 院系管理员自身无 departmentId 时操作他人 -> 403 且不触发 LLM
        TagAutoClassifyApplyRequest sameDeptReq = userProfileReq("2024013011");
        assertThrows(AccessDeniedException.class, () -> service.classifyAndApply(sameDeptReq, deptAdminOp("1000000099", null)));

        verify(llmClient, never()).complete(anyList(), any());
        verify(userTagFactRepository, never()).save(any());

        // 5. 同院系普通学生 -> 放行并落库
        TagAutoClassifyApplyResponse allowedResp = service.classifyAndApply(sameDeptReq, deptAdmin);
        assertTrue(allowedResp.isApplied());
        assertEquals("2024013011", allowedResp.getTargetId());
        assertEquals(UserTagFact.SOURCE_AI_AUTO, allowedResp.getSource());

        // 6. 院系管理员操作本人档案 -> 放行
        TagAutoClassifyApplyResponse selfResp = service.classifyAndApply(userProfileReq("1000000010"), deptAdmin);
        assertTrue(selfResp.isApplied());
        assertEquals("1000000010", selfResp.getTargetId());
        verify(userTagFactRepository, times(2)).save(any());
    }

    @Test
    void applyDoesNotPersistWhenMediumConfidenceUnconfirmedAndPersistsWhenConfirmed() {
        User user = new User();
        user.setUid("2024013001");
        when(userRepository.findByUid("2024013001")).thenReturn(Optional.of(user));
        when(userTagFactRepository.findByUserUidAndCapabilityIdAndSource(eq("2024013001"), any(), eq(UserTagFact.SOURCE_AI_AUTO)))
                .thenReturn(Optional.empty());
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"FULLSTACK_ENGINEERING\",\"capabilityCodes\":[\"SPRING_BOOT\"],\"confidence\":0.65,\"reason\":\"可能偏后端\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest unconfirmed = new TagAutoClassifyApplyRequest();
        unconfirmed.setText("做过一些接口开发");
        unconfirmed.setContextType(TagClassifyContextType.USER_PROFILE);
        unconfirmed.setTargetId("2024013001");
        unconfirmed.setConfirmed(false);

        TagAutoClassifyApplyResponse unconfirmedResp = service.classifyAndApply(unconfirmed, studentOp("2024013001"));
        assertFalse(unconfirmedResp.isApplied());
        assertEquals(TagClassifyDecision.PENDING_CONFIRM, unconfirmedResp.getDecision());
        verify(userTagFactRepository, never()).save(any());

        TagAutoClassifyApplyRequest confirmed = new TagAutoClassifyApplyRequest();
        confirmed.setText("做过一些接口开发");
        confirmed.setContextType(TagClassifyContextType.USER_PROFILE);
        confirmed.setTargetId("2024013001");
        confirmed.setConfirmed(true);

        TagAutoClassifyApplyResponse confirmedResp = service.classifyAndApply(confirmed, studentOp("2024013001"));
        assertTrue(confirmedResp.isApplied());
        assertEquals(UserTagFact.SOURCE_AI_AUTO, confirmedResp.getSource());
        verify(userTagFactRepository, times(1)).save(any());
    }

    @Test
    void applyNeverPersistsWhenLowConfidenceEvenIfConfirmed() {
        User user = new User();
        user.setUid("2024013001");
        when(userRepository.findByUid("2024013001")).thenReturn(Optional.of(user));
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"PYTHON\"],\"confidence\":0.30,\"reason\":\"低置信度\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest request = new TagAutoClassifyApplyRequest();
        request.setText("模糊描述");
        request.setContextType(TagClassifyContextType.USER_PROFILE);
        request.setTargetId("2024013001");
        request.setConfirmed(true);

        TagAutoClassifyApplyResponse response = service.classifyAndApply(request, studentOp("2024013001"));
        assertFalse(response.isApplied());
        assertEquals(TagClassifyDecision.IGNORED, response.getDecision());
        verify(userTagFactRepository, never()).save(any());
    }

    @Test
    void applyPersistsCompetitionAndWorkTagsWithSourceAndConfidence() {
        Competition competition = new Competition();
        competition.setId(10L);
        competition.setTitle("AI 创新赛");
        when(competitionRepository.findById(10L)).thenReturn(Optional.of(competition));
        when(competitionRepository.save(any(Competition.class))).thenAnswer(inv -> inv.getArgument(0));

        Work work = createOwnedWork(20L, 100L, "2024013001", 1L);
        when(workRepository.findById(20L)).thenReturn(Optional.of(work));
        when(workRepository.save(any(Work.class))).thenAnswer(inv -> inv.getArgument(0));

        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"MACHINE_LEARNING\"],\"confidence\":0.82,\"reason\":\"AI 领域\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest compReq = new TagAutoClassifyApplyRequest();
        compReq.setText("大模型与机器学习应用挑战赛");
        compReq.setContextType(TagClassifyContextType.COMPETITION);
        compReq.setTargetId("10");

        TagAutoClassifyApplyResponse compResp = service.classifyAndApply(compReq, adminOp("1000000001"));
        assertTrue(compResp.isApplied());
        assertTrue(competition.getDomainTags().contains(aiDomain));
        assertTrue(competition.getCapabilityTags().contains(mlCap));
        assertEquals(UserTagFact.SOURCE_AI_AUTO, competition.getTagSource());
        assertEquals(0.82, competition.getTagConfidence(), 1e-6);

        TagAutoClassifyApplyRequest workReq = new TagAutoClassifyApplyRequest();
        workReq.setText("基于机器学习的校园问答助手");
        workReq.setContextType(TagClassifyContextType.WORK);
        workReq.setTargetId("20");

        TagAutoClassifyApplyResponse workResp = service.classifyAndApply(workReq, studentOp("2024013001"));
        assertTrue(workResp.isApplied());
        assertEquals(aiDomain, work.getDomainTag());
        assertTrue(work.getCapabilityTags().contains(mlCap));
        assertEquals(UserTagFact.SOURCE_AI_AUTO, work.getTagSource());
        assertEquals(0.82, work.getTagConfidence(), 1e-6);
    }

    @Test
    void applyCompetitionRejectsStudentAndCrossDepartmentDeptAdminAndMissingCompetition() {
        Department dept1 = new Department();
        dept1.setId(1L);
        Competition competition = new Competition();
        competition.setId(10L);
        competition.setDepartment(dept1);

        when(competitionRepository.findById(10L)).thenReturn(Optional.of(competition));
        when(competitionRepository.findById(999L)).thenReturn(Optional.empty());

        TagAutoClassifyApplyRequest compReq = new TagAutoClassifyApplyRequest();
        compReq.setText("AI 大赛");
        compReq.setContextType(TagClassifyContextType.COMPETITION);
        compReq.setTargetId("10");

        assertThrows(AccessDeniedException.class,
                () -> service.classifyAndApply(compReq, studentOp("2024013001")));
        assertThrows(AccessDeniedException.class,
                () -> service.classifyAndApply(compReq, deptAdminOp("1000000010", 2L)));

        TagAutoClassifyApplyRequest missingCompReq = new TagAutoClassifyApplyRequest();
        missingCompReq.setText("AI 大赛");
        missingCompReq.setContextType(TagClassifyContextType.COMPETITION);
        missingCompReq.setTargetId("999");
        assertThrows(ResourceNotFoundException.class,
                () -> service.classifyAndApply(missingCompReq, teacherOp("1000000002")));

        TagAutoClassifyApplyRequest invalidCompReq = new TagAutoClassifyApplyRequest();
        invalidCompReq.setText("AI 大赛");
        invalidCompReq.setContextType(TagClassifyContextType.COMPETITION);
        invalidCompReq.setTargetId("-5");
        assertThrows(IllegalArgumentException.class,
                () -> service.classifyAndApply(invalidCompReq, adminOp("1000000001")));

        verify(llmClient, never()).complete(anyList(), any());
    }

    @Test
    void applyWorkEnforcesTeamOwnershipAndAdminTeacherPermissions() {
        Work work = createOwnedWork(20L, 100L, "2024013001", 1L);
        TeamMember regularMember = new TeamMember();
        regularMember.setTeam(work.getTeam());
        User memberUser = new User();
        memberUser.setUid("2024013002");
        regularMember.setUser(memberUser);
        regularMember.setRole("MEMBER");

        when(workRepository.findById(20L)).thenReturn(Optional.of(work));
        when(workRepository.findById(999L)).thenReturn(Optional.empty());
        when(workRepository.save(any(Work.class))).thenAnswer(inv -> inv.getArgument(0));
        when(teamMemberRepository.findByTeamIdAndUserUid(100L, "2024013002")).thenReturn(Optional.of(regularMember));
        when(teamMemberRepository.findByTeamIdAndUserUid(100L, "2024013099")).thenReturn(Optional.empty());
        when(teamMemberRepository.findByTeamIdAndUserUid(100L, "3000000001")).thenReturn(Optional.empty());
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"PYTHON\"],\"confidence\":0.84,\"reason\":\"Python项目\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest workReq = new TagAutoClassifyApplyRequest();
        workReq.setText("基于 Python 的作品");
        workReq.setContextType(TagClassifyContextType.WORK);
        workReq.setTargetId("20");

        // 1. 非所属队伍学生 -> AccessDeniedException（403）
        assertThrows(AccessDeniedException.class,
                () -> service.classifyAndApply(workReq, studentOp("2024013099")));
        // 2. 评审专家 -> AccessDeniedException（403）
        assertThrows(AccessDeniedException.class,
                () -> service.classifyAndApply(workReq, TagAutoClassifyService.OperatorContext.of("3000000001", List.of("ROLE_EXPERT"))));
        // 3. 其他学院的院系管理员 -> AccessDeniedException（403）
        assertThrows(AccessDeniedException.class,
                () -> service.classifyAndApply(workReq, deptAdminOp("1000000010", 2L)));
        // 4. 不存在的作品 -> ResourceNotFoundException（404）
        TagAutoClassifyApplyRequest missingWorkReq = new TagAutoClassifyApplyRequest();
        missingWorkReq.setText("不存在的作品");
        missingWorkReq.setContextType(TagClassifyContextType.WORK);
        missingWorkReq.setTargetId("999");
        assertThrows(ResourceNotFoundException.class,
                () -> service.classifyAndApply(missingWorkReq, studentOp("2024013099")));

        verify(llmClient, never()).complete(anyList(), any());
        verify(workRepository, never()).save(any());

        // 5. 所属队伍普通成员 -> 允许
        TagAutoClassifyApplyResponse memberResp = service.classifyAndApply(workReq, studentOp("2024013002"));
        assertTrue(memberResp.isApplied());
        assertEquals(aiDomain, work.getDomainTag());
        assertEquals(Set.of(pythonCap), work.getCapabilityTags());

        // 6. 教师、管理员与本学院院系管理员 -> 允许
        assertTrue(service.classifyAndApply(workReq, teacherOp("1000000002")).isApplied());
        assertTrue(service.classifyAndApply(workReq, adminOp("1000000001")).isApplied());
        assertTrue(service.classifyAndApply(workReq, deptAdminOp("1000000011", 1L)).isApplied());
    }

    @Test
    void applyWorkClearsOldCapabilitiesWhenDomainChanges() {
        Work work = createOwnedWork(20L, 100L, "2024013001", 1L);
        work.setDomainTag(aiDomain);
        work.setCapabilityTags(new LinkedHashSet<>(List.of(mlCap, pythonCap)));

        when(workRepository.findById(20L)).thenReturn(Optional.of(work));
        when(workRepository.save(any(Work.class))).thenAnswer(inv -> inv.getArgument(0));
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"FULLSTACK_ENGINEERING\",\"capabilityCodes\":[\"SPRING_BOOT\"],\"confidence\":0.88,\"reason\":\"切换至软件开发领域\"}",
                        "deepseek-chat"
                ));

        TagAutoClassifyApplyRequest req = new TagAutoClassifyApplyRequest();
        req.setText("基于 Spring Boot 的校园业务系统");
        req.setContextType(TagClassifyContextType.WORK);
        req.setTargetId("20");

        TagAutoClassifyApplyResponse resp = service.classifyAndApply(req, studentOp("2024013001"));
        assertTrue(resp.isApplied());
        assertEquals(softwareDomain, work.getDomainTag());
        assertEquals(Set.of(springBootCap), work.getCapabilityTags());
        assertFalse(work.getCapabilityTags().contains(mlCap));
    }

    private TagAutoClassifyApplyRequest userProfileReq(String targetUid) {
        TagAutoClassifyApplyRequest request = new TagAutoClassifyApplyRequest();
        request.setText("熟悉 Python 机器学习开发");
        request.setContextType(TagClassifyContextType.USER_PROFILE);
        request.setTargetId(targetUid);
        return request;
    }

    private User createUserWithDeptAndRole(String uid, Long deptId, String roleCode) {
        User user = new User();
        user.setUid(uid);
        Role role = new Role();
        role.setRoleCode(roleCode);
        user.setRoles(Set.of(role));
        UserProfile profile = new UserProfile();
        profile.setUserId(uid);
        profile.setUser(user);
        if (deptId != null) {
            Department department = new Department();
            department.setId(deptId);
            profile.setDepartment(department);
        }
        user.setProfile(profile);
        return user;
    }

    private Work createOwnedWork(Long workId, Long teamId, String captainUid, Long deptId) {
        Department dept = new Department();
        dept.setId(deptId);
        Competition comp = new Competition();
        comp.setId(10L);
        comp.setDepartment(dept);

        User captain = new User();
        captain.setUid(captainUid);

        Team team = new Team();
        team.setId(teamId);
        team.setCompetition(comp);
        team.setCaptain(captain);

        Work work = new Work();
        work.setId(workId);
        work.setTeam(team);
        work.setTitle("测试作品");
        return work;
    }

    private TagAutoClassifyService.OperatorContext studentOp(String uid) {
        return TagAutoClassifyService.OperatorContext.of(uid, List.of("ROLE_STUDENT"));
    }

    private TagAutoClassifyService.OperatorContext teacherOp(String uid) {
        return TagAutoClassifyService.OperatorContext.of(uid, List.of("ROLE_TEACHER"));
    }

    private TagAutoClassifyService.OperatorContext adminOp(String uid) {
        return TagAutoClassifyService.OperatorContext.of(uid, List.of("ROLE_ADMIN"));
    }

    private TagAutoClassifyService.OperatorContext deptAdminOp(String uid, Long deptId) {
        return TagAutoClassifyService.OperatorContext.of(uid, List.of("ROLE_DEPT_ADMIN"), deptId);
    }

    private Tag createTag(Long id, String code, String nameZh, String type, String status) {
        Tag tag = new Tag();
        tag.setId(id);
        tag.setCode(code);
        tag.setNameZh(nameZh);
        tag.setTagType(type);
        tag.setStatus(status);
        return tag;
    }
}
