package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.ai.AiAssistantMode;
import com.example.subject_competition_management_system.dto.ai.AiChatRequest;
import com.example.subject_competition_management_system.dto.ai.AiChatResponse;
import com.example.subject_competition_management_system.dto.ai.AiResponseSource;
import com.example.subject_competition_management_system.dto.ai.SkillAnalysisResponse;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.PeerEndorsementRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.example.subject_competition_management_system.repository.ReviewRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiAssistantFacadeTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private CompetitionRepository competitionRepository;
    @Mock
    private TeamRepository teamRepository;
    @Mock
    private TeamMemberRepository teamMemberRepository;
    @Mock
    private TeamRecruitmentRepository teamRecruitmentRepository;
    @Mock
    private PeerEndorsementRepository peerEndorsementRepository;
    @Mock
    private WorkRepository workRepository;
    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private RecommendationService recommendationService;
    @Mock
    private AiAssistantService aiAssistantService;
    @Mock
    private LlmClient llmClient;
    @Mock
    private AiPromptBuilder aiPromptBuilder;
    @Mock
    private MeterRegistry meterRegistry;
    @Mock
    private Counter counter;

    private AiAssistantFacade aiAssistantFacade;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(meterRegistry.counter(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(String[].class)))
                .thenReturn(counter);
        when(aiAssistantService.buildRuleConsultFallbackResponse(anyString(), nullable(Competition.class), anyList()))
                .thenCallRealMethod();
        aiAssistantFacade = new AiAssistantFacade(
                userRepository,
                userProfileRepository,
                competitionRepository,
                teamRepository,
                teamMemberRepository,
                teamRecruitmentRepository,
                peerEndorsementRepository,
                workRepository,
                reviewRepository,
                recommendationService,
                aiAssistantService,
                llmClient,
                aiPromptBuilder,
                meterRegistry
        );
    }

    @Test
    void getProfileAnalysisReturnsCompletionGuidanceWhenProfileMissing() {
        User student = createUser("u1001", "ROLE_STUDENT");
        when(userRepository.findByUid("u1001")).thenReturn(Optional.of(student));
        when(userProfileRepository.findByUserId("u1001")).thenReturn(Optional.empty());

        SkillAnalysisResponse response = aiAssistantFacade.getProfileAnalysis("u1001");

        assertTrue(response.getSummary().contains("尚未建立完整个人画像"));
        assertTrue(response.getProfileCompletionSuggestions().contains("完善个人资料"));
    }

    @Test
    void getTeamSuggestionsRejectsTeacherRole() {
        User teacher = createUser("t1001", "ROLE_TEACHER");
        when(userRepository.findByUid("t1001")).thenReturn(Optional.of(teacher));

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> aiAssistantFacade.getTeamSuggestions("t1001", null));

        assertTrue(exception.getMessage().contains("暂不支持组队建议"));
    }

    @Test
    void chatUsesCurrentCompetitionRuleContextWhenCompetitionProvided() {
        User student = createUser("u1001", "ROLE_STUDENT");
        Competition competition = createCompetition(
                1L,
                "软件设计大赛",
                "报名要求：每队 3 人以上，需在截止前提交完整作品。",
                "面向软件工程方向学生开放。"
        );

        AiChatRequest request = new AiChatRequest();
        request.setMode(AiAssistantMode.CONSULT);
        request.setCompetitionId(1L);
        request.setMessage("报名有什么要求？");

        when(userRepository.findByUid("u1001")).thenReturn(Optional.of(student));
        when(competitionRepository.findById(1L)).thenReturn(Optional.of(competition));
        when(competitionRepository.findActiveCompetitions(null)).thenReturn(List.of(competition));
        when(recommendationService.getRecommendedCompetitions("u1001")).thenReturn(Collections.emptyList());
        when(aiPromptBuilder.buildRuleConsultPrompt(any(), anyString(), any(), anyString()))
                .thenReturn(List.of(new LlmClient.PromptMessage("system", "test")));
        when(llmClient.complete(anyList())).thenReturn(LlmClient.CompletionResult.success("结论：需要 3 人以上组队。", "test-model"));

        AiChatResponse response = aiAssistantFacade.chat("u1001", request);

        assertEquals(AiResponseSource.LLM, response.getResponseSource());
        assertTrue(response.getReply().contains("3 人以上"));
        assertTrue(response.getReferences().stream().anyMatch(item -> "软件设计大赛".equals(item.getTitle())));

        ArgumentCaptor<String> contextCaptor = ArgumentCaptor.forClass(String.class);
        verify(aiPromptBuilder).buildRuleConsultPrompt(eq(student), eq("报名有什么要求？"), eq(competition), contextCaptor.capture());
        assertTrue(contextCaptor.getValue().contains("每队 3 人以上"));
    }

    @Test
    void chatReturnsRuleFallbackWhenNoRuleSnippetMatches() {
        User student = createUser("u1002", "ROLE_STUDENT");
        Competition competition = createCompetition(
                2L,
                "创意展示赛",
                "欢迎提交原创项目成果。",
                "本竞赛聚焦创意思维与展示表达。"
        );

        AiChatRequest request = new AiChatRequest();
        request.setMode(AiAssistantMode.CONSULT);
        request.setMessage("哪些比赛要求3人以上组队？");

        when(userRepository.findByUid("u1002")).thenReturn(Optional.of(student));
        when(competitionRepository.findActiveCompetitions(null)).thenReturn(List.of(competition));
        when(recommendationService.getRecommendedCompetitions("u1002")).thenReturn(Collections.emptyList());

        AiChatResponse response = aiAssistantFacade.chat("u1002", request);

        assertEquals(AiResponseSource.FALLBACK, response.getResponseSource());
        assertTrue(response.getReply().contains("当前规则上下文不足"));
        verify(llmClient, never()).complete(anyList());
    }

    @Test
    void chatFallsBackToMatchedRuleSummaryWhenModelUnavailable() {
        User student = createUser("u1003", "ROLE_STUDENT");
        Competition first = createCompetition(
                3L,
                "软件设计挑战赛",
                "参赛队伍不少于3人，最多5人，报名时需填写完整成员信息。",
                "聚焦软件设计与实现。"
        );
        Competition second = createCompetition(
                4L,
                "数据建模竞赛",
                "每队至少3人，可跨专业组队，作品需按要求提交。",
                "面向数据分析与建模方向。"
        );

        AiChatRequest request = new AiChatRequest();
        request.setMode(AiAssistantMode.CONSULT);
        request.setMessage("哪些比赛要求3人以上组队？");

        when(userRepository.findByUid("u1003")).thenReturn(Optional.of(student));
        when(competitionRepository.findActiveCompetitions(null)).thenReturn(List.of(first, second));
        when(recommendationService.getRecommendedCompetitions("u1003")).thenReturn(Collections.emptyList());
        when(aiPromptBuilder.buildRuleConsultPrompt(any(), anyString(), any(), anyString()))
                .thenReturn(List.of(new LlmClient.PromptMessage("system", "test")));
        when(llmClient.complete(anyList())).thenReturn(LlmClient.CompletionResult.fallback("模型暂时不可用"));

        AiChatResponse response = aiAssistantFacade.chat("u1003", request);

        assertEquals(AiResponseSource.FALLBACK, response.getResponseSource());
        assertTrue(response.isDegraded());
        assertTrue(response.getWarning().contains("模型暂时不可用"));
        assertTrue(response.getReply().contains("软件设计挑战赛"));
        assertTrue(response.getReply().contains("数据建模竞赛"));
        assertEquals(2, response.getReferences().size());
    }

    @Test
    void skillAnalysisFallbackDoesNotBindEndorsementsToRecommendationAccuracy() {
        when(aiAssistantService.buildSkillAnalysisFallback(nullable(com.example.subject_competition_management_system.entity.UserProfile.class), any(SkillAnalysisResponse.class), anyList()))
                .thenCallRealMethod();
        SkillAnalysisResponse analysis = new SkillAnalysisResponse();
        analysis.setStrengths(List.of("Python"));
        analysis.setWeaknesses(List.of("缺少参赛记录"));

        String fallback = aiAssistantService.buildSkillAnalysisFallback(null, analysis, Collections.emptyList());

        assertTrue(fallback.contains("技能标签与竞赛项目经历"));
        assertTrue(fallback.contains("队友背书将作为协作信誉展示在个人技能画像中"));
        assertTrue(!fallback.contains("背书信息，提升推荐准确度"));
    }

    private User createUser(String uid, String roleCode) {
        Role role = new Role();
        role.setRoleCode(roleCode);

        User user = new User();
        user.setUid(uid);
        user.setNickname(uid);
        user.setRoles(Set.of(role));
        return user;
    }

    private Competition createCompetition(Long id, String title, String rules, String description) {
        Competition competition = new Competition();
        competition.setId(id);
        competition.setTitle(title);
        competition.setRules(rules);
        competition.setDescription(description);
        competition.setType("学科竞赛");
        competition.setLevel("校级");
        competition.setHostUnit("计算机学院");
        competition.setStatus(Competition.STATUS_REGISTRATION);
        competition.setRegEndTime(LocalDateTime.of(2026, 4, 20, 18, 0));
        return competition;
    }
}
