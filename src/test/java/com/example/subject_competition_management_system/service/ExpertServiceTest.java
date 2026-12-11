package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserExpertTag;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExpertServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompetitionRepository competitionRepository;

    @Mock
    private RecommendationService recommendationService;

    @Mock
    private UnifiedTagService unifiedTagService;

    @InjectMocks
    private ExpertService expertService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(recommendationService.normalizeTag(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0, String.class).toLowerCase());
    }

    @Test
    void testFindMatchingExperts_DirectMatch() {
        Long competitionId = 1L;
        Competition competition = new Competition();
        ExpertTag tag = new ExpertTag();
        tag.setId(10L);
        tag.setName("Software Engineering");
        competition.setExpertTags(Set.of(tag));

        User teacher = new User();
        teacher.setUid("T001");
        teacher.setRoles(Set.of(role("ROLE_TEACHER")));
        UserProfile profile = new UserProfile();
        profile.setUserExpertTags(Set.of(userExpertTag(teacher, tag)));
        profile.setUser(teacher);
        teacher.setProfile(profile);

        when(competitionRepository.findById(competitionId)).thenReturn(Optional.of(competition));
        when(userRepository.findAll()).thenReturn(List.of(teacher));
        when(recommendationService.getCompetitionDomainNames(competition)).thenReturn(Set.of("software engineering"));
        when(recommendationService.getCompetitionCapabilityNames(competition)).thenReturn(Set.of());
        when(recommendationService.getUserReviewDomainNames(profile)).thenReturn(Set.of("software engineering"));
        when(recommendationService.getUserCapabilityNames(profile)).thenReturn(Set.of("software engineering"));
        when(recommendationService.getDomainToSkillMap()).thenReturn(Map.of());
        when(unifiedTagService.getUserTagProfile("T001")).thenReturn(new UserTagProfileDto());
        doNothing().when(recommendationService).populateSkillProfile(anyString(), any(), any(), any(), any(), any(), any());

        List<UserPublicProfileResponse> results = expertService.findMatchingExperts(competitionId);

        assertEquals(1, results.size());
        assertEquals(3.0, results.get(0).getMatchScore());
        assertTrue(results.get(0).getMatchReason().contains("领域直连"));
    }

    @Test
    void testFindMatchingExperts_SemanticBridge() {
        Long competitionId = 1L;
        Competition competition = new Competition();
        ExpertTag tag = new ExpertTag();
        tag.setId(10L);
        tag.setName("Software Engineering");
        ExpertTag javaTag = new ExpertTag();
        javaTag.setId(20L);
        javaTag.setName("Java");
        tag.setRelatedTags(List.of(javaTag));
        competition.setExpertTags(Set.of(tag));

        User teacher = new User();
        teacher.setUid("T002");
        teacher.setRoles(Set.of(role("ROLE_TEACHER")));
        UserProfile profile = new UserProfile();
        profile.setUserExpertTags(Set.of(userExpertTag(teacher, javaTag)));
        profile.setUser(teacher);
        teacher.setProfile(profile);

        when(competitionRepository.findById(competitionId)).thenReturn(Optional.of(competition));
        when(userRepository.findAll()).thenReturn(List.of(teacher));
        when(recommendationService.getCompetitionDomainNames(competition)).thenReturn(Set.of("software engineering"));
        when(recommendationService.getCompetitionCapabilityNames(competition)).thenReturn(Set.of());
        when(recommendationService.getUserReviewDomainNames(profile)).thenReturn(Set.of());
        when(recommendationService.getUserCapabilityNames(profile)).thenReturn(Set.of("java"));
        when(recommendationService.getDomainToSkillMap()).thenReturn(Map.of("software engineering", Set.of("java")));
        when(unifiedTagService.getUserTagProfile("T002")).thenReturn(new UserTagProfileDto());
        doNothing().when(recommendationService).populateSkillProfile(anyString(), any(), any(), any(), any(), any(), any());

        List<UserPublicProfileResponse> results = expertService.findMatchingExperts(competitionId);

        assertEquals(1, results.size());
        assertEquals(1.75, results.get(0).getMatchScore());
        assertTrue(results.get(0).getMatchReason().contains("能力支撑"));
        assertTrue(results.get(0).getMatchReason().toLowerCase().contains("java"));
    }

    private Role role(String roleCode) {
        Role role = new Role();
        role.setRoleCode(roleCode);
        return role;
    }

    private UserExpertTag userExpertTag(User user, ExpertTag tag) {
        UserExpertTag userExpertTag = new UserExpertTag();
        UserExpertTag.UserExpertTagId id = new UserExpertTag.UserExpertTagId(user.getUid(), tag.getId());
        userExpertTag.setId(id);
        userExpertTag.setUser(user);
        userExpertTag.setExpertTag(tag);
        userExpertTag.setXp(120);
        userExpertTag.setLevel(1);
        return userExpertTag;
    }
}
