package com.example.subject_competition_management_system.controller;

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
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.LlmClient;
import com.example.subject_competition_management_system.service.TagAutoClassifyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TagAutoClassifyControllerTest {

    @Mock
    private TagAutoClassifyService tagAutoClassifyService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        TagAutoClassifyController controller = new TagAutoClassifyController(tagAutoClassifyService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void autoClassifyEndpointReturnsSuggestionWithoutPersisting() throws Exception {
        TagAutoClassifyResponse response = new TagAutoClassifyResponse();
        response.setDomainCode("AI_LLM_APPLICATION");
        response.setCapabilityCodes(List.of("MACHINE_LEARNING", "PYTHON"));
        response.setConfidence(0.89);
        response.setReason("匹配智能应用领域");
        response.setDecision(TagClassifyDecision.AUTO_APPLY);
        response.setDegraded(false);

        when(tagAutoClassifyService.classify("大模型智能问答竞赛", TagClassifyContextType.COMPETITION))
                .thenReturn(response);

        mockMvc.perform(post("/api/tags/auto-classify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "大模型智能问答竞赛",
                                  "contextType": "COMPETITION"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domainCode").value("AI_LLM_APPLICATION"))
                .andExpect(jsonPath("$.capabilityCodes[0]").value("MACHINE_LEARNING"))
                .andExpect(jsonPath("$.capabilityCodes[1]").value("PYTHON"))
                .andExpect(jsonPath("$.confidence").value(0.89))
                .andExpect(jsonPath("$.reason").value("匹配智能应用领域"))
                .andExpect(jsonPath("$.decision").value("AUTO_APPLY"))
                .andExpect(jsonPath("$.degraded").value(false));

        verify(tagAutoClassifyService, never()).classifyAndApply(any(), any());
    }

    @Test
    void autoClassifyApplyEndpointPersistsForSelfProfile() throws Exception {
        setPrincipal("2024013001", "ROLE_STUDENT");

        TagAutoClassifyResponse base = new TagAutoClassifyResponse();
        base.setDomainCode("AI_LLM_APPLICATION");
        base.setCapabilityCodes(List.of("PYTHON"));
        base.setConfidence(0.85);
        base.setReason("熟悉 Python");
        base.setDecision(TagClassifyDecision.AUTO_APPLY);

        TagAutoClassifyApplyResponse applyResponse = TagAutoClassifyApplyResponse.from(
                base, true, UserTagFact.SOURCE_AI_AUTO, "2024013001"
        );
        when(tagAutoClassifyService.classifyAndApply(
                any(TagAutoClassifyApplyRequest.class),
                argThat(op -> op != null && "2024013001".equals(op.uid()))
        )).thenReturn(applyResponse);

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python 数据分析与机器学习",
                                  "contextType": "USER_PROFILE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.source").value("AI_AUTO"))
                .andExpect(jsonPath("$.targetId").value("2024013001"))
                .andExpect(jsonPath("$.confidence").value(0.85));
    }

    @Test
    void autoClassifyApplyRejectsStudentModifyingOtherUsersProfile() throws Exception {
        setPrincipal("2024013001", "ROLE_STUDENT");

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "2024013002"
                                }
                                """))
                .andExpect(status().isForbidden());

        verify(tagAutoClassifyService, never()).classifyAndApply(any(), any());
    }

    @Test
    void autoClassifyApplyAllowsTeacherForCompetitionAndRejectsStudent() throws Exception {
        setPrincipal("2024013001", "ROLE_STUDENT");
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "全国AI创新赛",
                                  "contextType": "COMPETITION",
                                  "targetId": "10"
                                }
                                """))
                .andExpect(status().isForbidden());
        verify(tagAutoClassifyService, never()).classifyAndApply(any(), any());

        setPrincipal("1000000002", "ROLE_TEACHER");
        TagAutoClassifyResponse base = new TagAutoClassifyResponse();
        base.setDomainCode("AI_LLM_APPLICATION");
        base.setCapabilityCodes(List.of("MACHINE_LEARNING"));
        base.setConfidence(0.88);
        base.setDecision(TagClassifyDecision.AUTO_APPLY);
        when(tagAutoClassifyService.classifyAndApply(
                any(TagAutoClassifyApplyRequest.class),
                argThat(op -> op != null && "1000000002".equals(op.uid()) && op.isTeacher())
        )).thenReturn(TagAutoClassifyApplyResponse.from(base, true, UserTagFact.SOURCE_AI_AUTO, "10"));

        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "全国AI创新赛",
                                  "contextType": "COMPETITION",
                                  "targetId": "10"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.targetId").value("10"));
    }

    @Test
    void autoClassifyApplyMapsServiceNotFoundAndForbiddenAndBadRequest() throws Exception {
        setPrincipal("2024013001", "ROLE_STUDENT");

        doThrow(new ResourceNotFoundException("作品不存在: 999"))
                .when(tagAutoClassifyService).classifyAndApply(any(), any());
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "作品说明",
                                  "contextType": "WORK",
                                  "targetId": "999"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("作品不存在: 999"));

        doThrow(new AccessDeniedException("无权修改他人作品"))
                .when(tagAutoClassifyService).classifyAndApply(any(), any());
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "作品说明",
                                  "contextType": "WORK",
                                  "targetId": "20"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权修改他人作品"));

        doThrow(new IllegalArgumentException("作品ID格式非法: abc"))
                .when(tagAutoClassifyService).classifyAndApply(any(), any());
        mockMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "作品说明",
                                  "contextType": "WORK",
                                  "targetId": "abc"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("作品ID格式非法: abc"));
    }

    @Test
    void autoClassifyApplyWorkEnforcesOwnershipEndToEndWithRealService() throws Exception {
        TagRepository tagRepository = mock(TagRepository.class);
        LlmClient llmClient = mock(LlmClient.class);
        UserRepository userRepository = mock(UserRepository.class);
        UserTagFactRepository userTagFactRepository = mock(UserTagFactRepository.class);
        CompetitionRepository competitionRepository = mock(CompetitionRepository.class);
        WorkRepository workRepository = mock(WorkRepository.class);
        TeamMemberRepository teamMemberRepository = mock(TeamMemberRepository.class);

        Tag mlCap = createTag(3L, "MACHINE_LEARNING", "机器学习", Tag.TYPE_CAPABILITY);
        Tag aiDomain = createTag(1L, "AI_LLM_APPLICATION", "智能应用", Tag.TYPE_DOMAIN);
        aiDomain.setCapabilityTags(new LinkedHashSet<>(List.of(mlCap)));

        when(tagRepository.findActiveByTagTypeWithCapabilities(Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE))
                .thenReturn(List.of(aiDomain));
        when(tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE))
                .thenReturn(List.of(mlCap));
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"MACHINE_LEARNING\"],\"confidence\":0.90,\"reason\":\"智能问答\"}",
                        "deepseek-chat"
                ));

        Department dept = new Department();
        dept.setId(1L);
        Competition comp = new Competition();
        comp.setId(10L);
        comp.setDepartment(dept);

        User captain = new User();
        captain.setUid("2024013001");
        User member = new User();
        member.setUid("2024013002");

        Team team = new Team();
        team.setId(100L);
        team.setCompetition(comp);
        team.setCaptain(captain);

        TeamMember memberRow = new TeamMember();
        memberRow.setTeam(team);
        memberRow.setUser(member);
        memberRow.setRole("MEMBER");

        Work work = new Work();
        work.setId(20L);
        work.setTeam(team);
        work.setTitle("校园智能问答作品");

        when(workRepository.findById(20L)).thenReturn(Optional.of(work));
        when(workRepository.findById(999L)).thenReturn(Optional.empty());
        when(workRepository.save(any(Work.class))).thenAnswer(inv -> inv.getArgument(0));
        when(teamMemberRepository.findByTeamIdAndUserUid(100L, "2024013002")).thenReturn(Optional.of(memberRow));
        when(teamMemberRepository.findByTeamIdAndUserUid(100L, "2024013099")).thenReturn(Optional.empty());

        TagAutoClassifyService realService = new TagAutoClassifyService(
                tagRepository,
                llmClient,
                new ObjectMapper(),
                new TagAutoClassifyProperties(),
                userRepository,
                userTagFactRepository,
                competitionRepository,
                workRepository,
                teamMemberRepository
        );
        MockMvc realMvc = MockMvcBuilders.standaloneSetup(new TagAutoClassifyController(realService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        // 1. 非所属队伍的普通学生 -> 403 Forbidden（且不触发 LLM 与落库）
        setPrincipal("2024013099", "ROLE_STUDENT");
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "恶意覆盖他人作品标签",
                                  "contextType": "WORK",
                                  "targetId": "20"
                                }
                                """))
                .andExpect(status().isForbidden());
        verify(llmClient, never()).complete(anyList(), any());
        verify(workRepository, never()).save(any());

        // 2. 作品不存在 -> 404 Not Found
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "不存在的作品",
                                  "contextType": "WORK",
                                  "targetId": "999"
                                }
                                """))
                .andExpect(status().isNotFound());

        // 3. 所属队伍普通成员 -> 200 OK 且落库
        setPrincipal("2024013002", "ROLE_STUDENT");
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "基于机器学习的校园智能问答作品",
                                  "contextType": "WORK",
                                  "targetId": "20"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.source").value("AI_AUTO"))
                .andExpect(jsonPath("$.targetId").value("20"));

        // 4. 教师角色 -> 200 OK
        setPrincipal("1000000002", "ROLE_TEACHER");
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "基于机器学习的校园智能问答作品",
                                  "contextType": "WORK",
                                  "targetId": "20"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true));

        // 5. 管理员角色 -> 200 OK
        setPrincipal("1000000001", "ROLE_ADMIN");
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "基于机器学习的校园智能问答作品",
                                  "contextType": "WORK",
                                  "targetId": "20"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true));
    }

    @Test
    void autoClassifyApplyUserProfileEnforcesDeptAdminBoundariesEndToEndWithRealService() throws Exception {
        TagRepository tagRepository = mock(TagRepository.class);
        LlmClient llmClient = mock(LlmClient.class);
        UserRepository userRepository = mock(UserRepository.class);
        UserTagFactRepository userTagFactRepository = mock(UserTagFactRepository.class);
        CompetitionRepository competitionRepository = mock(CompetitionRepository.class);
        WorkRepository workRepository = mock(WorkRepository.class);
        TeamMemberRepository teamMemberRepository = mock(TeamMemberRepository.class);

        Tag pythonCap = createTag(9L, "PYTHON", "Python", Tag.TYPE_CAPABILITY);
        Tag aiDomain = createTag(1L, "AI_LLM_APPLICATION", "智能应用", Tag.TYPE_DOMAIN);
        aiDomain.setCapabilityTags(new LinkedHashSet<>(List.of(pythonCap)));

        when(tagRepository.findActiveByTagTypeWithCapabilities(Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE))
                .thenReturn(List.of(aiDomain));
        when(tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE))
                .thenReturn(List.of(pythonCap));
        when(llmClient.complete(anyList(), any(LlmClient.CompletionOptions.class)))
                .thenReturn(LlmClient.CompletionResult.success(
                        "{\"domainCode\":\"AI_LLM_APPLICATION\",\"capabilityCodes\":[\"PYTHON\"],\"confidence\":0.90,\"reason\":\"擅长Python\"}",
                        "deepseek-chat"
                ));

        User sameDeptStudent = createUserWithDeptAndRole("2024013011", 1L, "ROLE_STUDENT");
        User otherDeptStudent = createUserWithDeptAndRole("2024013012", 2L, "ROLE_STUDENT");
        User noDeptStudent = createUserWithDeptAndRole("2024013014", null, "ROLE_STUDENT");
        User sameDeptAdmin = createUserWithDeptAndRole("1000000001", 1L, "ROLE_ADMIN");

        when(userRepository.findByUid("2024013011")).thenReturn(Optional.of(sameDeptStudent));
        when(userRepository.findByUid("2024013012")).thenReturn(Optional.of(otherDeptStudent));
        when(userRepository.findByUid("2024013014")).thenReturn(Optional.of(noDeptStudent));
        when(userRepository.findByUid("1000000001")).thenReturn(Optional.of(sameDeptAdmin));
        when(userTagFactRepository.findByUserUidAndCapabilityIdAndSource(any(), any(), any()))
                .thenReturn(Optional.empty());

        TagAutoClassifyService realService = new TagAutoClassifyService(
                tagRepository,
                llmClient,
                new ObjectMapper(),
                new TagAutoClassifyProperties(),
                userRepository,
                userTagFactRepository,
                competitionRepository,
                workRepository,
                teamMemberRepository
        );
        MockMvc realMvc = MockMvcBuilders.standaloneSetup(new TagAutoClassifyController(realService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();

        setPrincipal("1000000010", "ROLE_DEPT_ADMIN", 1L);

        // 1. 跨院系用户 -> 403 Forbidden
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "2024013012"
                                }
                                """))
                .andExpect(status().isForbidden());

        // 2. 无院系用户 -> 403 Forbidden
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "2024013014"
                                }
                                """))
                .andExpect(status().isForbidden());

        // 3. 目标为 ROLE_ADMIN（即使同院系） -> 403 Forbidden
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "1000000001"
                                }
                                """))
                .andExpect(status().isForbidden());

        verify(llmClient, never()).complete(anyList(), any());
        verify(userTagFactRepository, never()).save(any());

        // 4. 同院系普通学生 -> 200 OK 且落库
        realMvc.perform(post("/api/tags/auto-classify/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "熟悉 Python",
                                  "contextType": "USER_PROFILE",
                                  "targetId": "2024013011"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.source").value("AI_AUTO"))
                .andExpect(jsonPath("$.targetId").value("2024013011"));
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

    private Tag createTag(Long id, String code, String nameZh, String type) {
        Tag tag = new Tag();
        tag.setId(id);
        tag.setCode(code);
        tag.setNameZh(nameZh);
        tag.setTagType(type);
        tag.setStatus(Tag.STATUS_ACTIVE);
        return tag;
    }

    private void setPrincipal(String uid, String role) {
        setPrincipal(uid, role, null);
    }

    private void setPrincipal(String uid, String role, Long departmentId) {
        UserDetailsImpl principal = new UserDetailsImpl(
                uid,
                uid + "@scms.local",
                uid,
                null,
                "secret",
                departmentId,
                true,
                List.of(new SimpleGrantedAuthority(role))
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }
}
