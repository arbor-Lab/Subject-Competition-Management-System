package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.team.RecruitmentRequest;
import com.example.subject_competition_management_system.dto.team.RecruitmentResponse;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.entity.Tag;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.TeamRecruitment;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import com.example.subject_competition_management_system.repository.TagRepository;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class TeamRecruitmentService {

    @Autowired
    private TeamRecruitmentRepository recruitmentRepository;

    @Autowired
    private TeamRepository teamRepository;
    
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TeamService teamService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    private static final int MAX_RECRUITMENTS_PER_TEAM = 5;

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "activeRecruitments", allEntries = true),
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public RecruitmentResponse createRecruitment(RecruitmentRequest request, String userId) {
        Team team = teamRepository.findById(Objects.requireNonNull(request.getTeamId()))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        User requester = userRepository.findByUid(userId).orElseThrow(() -> new RuntimeException("用户不存在"));
        boolean isAdmin = requester.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_ADMIN"));

        // 检查队伍状态是否允许管理
        teamService.checkTeamActionAllowed(team, isAdmin);

        if (!team.getCaptain().getUid().equals(userId) && !isAdmin) {
            throw new RuntimeException("只有队长可以发布招募信息");
        }

        // 检查队伍状态
        if (Team.STATUS_REGISTERED.equals(team.getStatus()) || 
            Team.STATUS_COMPETING.equals(team.getStatus()) || 
            Team.STATUS_ENDED.equals(team.getStatus())) {
            throw new RuntimeException("该队伍已报名或竞赛已结束，无法发布新招募");
        }

        // 检查竞赛报名是否已结束
        Competition comp = team.getCompetition();
        if (comp.getRegEndTime() != null && LocalDateTime.now().isAfter(comp.getRegEndTime())) {
            throw new RuntimeException("该竞赛报名已截止，无法发布新招募");
        }

        // Check recruitment limit
        List<TeamRecruitment> activeRecruitments = recruitmentRepository.findByTeamIdAndStatus(team.getId(), 1);
        if (activeRecruitments.size() >= MAX_RECRUITMENTS_PER_TEAM) {
            throw new RuntimeException("每个队伍最多只能发布 " + MAX_RECRUITMENTS_PER_TEAM + " 条进行中的招募信息");
        }

        TeamRecruitment recruitment = new TeamRecruitment();
        recruitment.setTeam(team);
        
        // 设置招募要求，如果为空则使用默认值
        String desc = request.getRequirementDesc();
        if (desc == null || desc.trim().isEmpty()) {
            recruitment.setRequirementDesc("招募Vue3前端开发工程师，负责页面组件开发和性能优化，要求熟悉TypeScript和Pinia");
        } else {
            recruitment.setRequirementDesc(desc);
        }

        if (request.getRequiredTags() != null) {
            recruitment.setRequiredTagEntities(resolveTags(request.getRequiredTags()));
        } else {
            recruitment.setRequiredTagEntities(java.util.Collections.emptySet());
        }

        if (request.getRequiredCapabilityIds() != null) {
            recruitment.setRequiredCapabilityEntities(resolveCapabilities(request.getRequiredCapabilityIds()));
        } else {
            recruitment.setRequiredCapabilityEntities(java.util.Collections.emptySet());
        }
        recruitment.setStatus(1);
        recruitment.setCreateTime(LocalDateTime.now());

        recruitment = recruitmentRepository.save(recruitment);
        
        // Sync team status
        syncTeamIsRecruitingStatus(team);
        
        return mapToResponse(recruitment);
    }
    
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "activeRecruitments", allEntries = true),
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void stopRecruitment(Long teamId, String userId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));

        if (!team.getCaptain().getUid().equals(userId)) {
            throw new RuntimeException("只有队长可以停止招募");
        }
        
        stopAllRecruitmentsForTeam(teamId);
    }

    /**
     * 停止该队伍的所有招募信息（内部使用，不校验权限）
     */
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "activeRecruitments", allEntries = true),
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void stopAllRecruitmentsForTeam(Long teamId) {
        Team team = teamRepository.findById(Objects.requireNonNull(teamId))
                .orElseThrow(() -> new RuntimeException("队伍不存在"));
        
        List<TeamRecruitment> recruitments = recruitmentRepository.findByTeamIdAndStatus(teamId, 1);
        if (!recruitments.isEmpty()) {
            for (TeamRecruitment r : recruitments) {
                r.setStatus(0);
            }
            recruitmentRepository.saveAll(Objects.requireNonNull(recruitments));
            
            // Sync team status
            syncTeamIsRecruitingStatus(team);
        }
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "activeRecruitments", allEntries = true),
            @CacheEvict(value = "recTeammates", allEntries = true),
            @CacheEvict(value = "recAdvisors", allEntries = true)
    })
    public void stopRecruitmentById(Long recruitmentId, String userId) {
        TeamRecruitment recruitment = recruitmentRepository.findById(Objects.requireNonNull(recruitmentId))
                .orElseThrow(() -> new RuntimeException("招募信息不存在"));

        if (!recruitment.getTeam().getCaptain().getUid().equals(userId)) {
            throw new RuntimeException("只有队长可以停止招募");
        }

        recruitment.setStatus(0);
        recruitmentRepository.save(recruitment);

        // Sync team status
        syncTeamIsRecruitingStatus(recruitment.getTeam());
    }

    public void syncTeamIsRecruitingStatus(Team team) {
        List<TeamRecruitment> activeRecruitments = recruitmentRepository.findByTeamIdAndStatus(team.getId(), 1);
        boolean isRecruiting = !activeRecruitments.isEmpty();
        if (team.getIsRecruiting() != isRecruiting) {
            team.setIsRecruiting(isRecruiting);
            teamRepository.save(team);
        }
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "activeRecruitments")
    public List<RecruitmentResponse> getAllActiveRecruitments() {
        return recruitmentRepository.findByStatusOrderByCreateTimeDesc(1).stream()
                .map(this::mapToResponse)
                .filter(r -> r.getRegistrationClosed() != null && !r.getRegistrationClosed())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RecruitmentResponse> getRecruitmentsByTag(String tag) {
        return recruitmentRepository.findByStatusOrderByCreateTimeDesc(1).stream()
                .map(this::mapToResponse)
                .filter(r -> r.getRegistrationClosed() != null && !r.getRegistrationClosed())
                .filter(r -> r.getRequiredTags() != null && r.getRequiredTags().contains(tag))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RecruitmentResponse> getRecruitmentsByCompetition(Long competitionId) {
        return recruitmentRepository.findByCompetitionId(competitionId).stream()
                .map(this::mapToResponse)
                .filter(r -> r.getRegistrationClosed() != null && !r.getRegistrationClosed())
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<RecruitmentResponse> getMyTeamRecruitments(String userId) {
        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        return memberships.stream()
                .map(TeamMember::getTeam)
                .flatMap(team -> recruitmentRepository.findByTeamId(team.getId()).stream())
                .filter(r -> r.getStatus() == 1) // Only active? Or all? User said "Manage posted recruitments", maybe history too?
                // "Manage posted recruitments (revocable)" implies active ones. 
                // But teammates can "view". 
                // Let's return all for now, or maybe just active ones. 
                // If I revoke it (status=0), it should disappear or show as "Stopped".
                // Let's return all and let frontend filter or show status.
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private RecruitmentResponse mapToResponse(TeamRecruitment tr) {
        RecruitmentResponse response = new RecruitmentResponse();
        response.setId(tr.getId());
        response.setTeamId(tr.getTeam().getId());
        response.setTeamName(tr.getTeam().getName());
        response.setCaptainUid(tr.getTeam().getCaptain().getUid());
        response.setCaptainName(UserNameUtils.resolveDisplayName(tr.getTeam().getCaptain()));
        response.setCaptainAvatar(tr.getTeam().getCaptain().getAvatar());
        response.setCaptainRoles(tr.getTeam().getCaptain().getRoles().stream()
            .map(com.example.subject_competition_management_system.entity.Role::getRoleCode)
            .collect(Collectors.toList()));
        response.setCompetitionTitle(tr.getTeam().getCompetition().getTitle());
        response.setCompetitionId(tr.getTeam().getCompetition().getId());
        
        // Calculate if registration is closed
        LocalDateTime now = LocalDateTime.now();
        com.example.subject_competition_management_system.entity.Competition comp = tr.getTeam().getCompetition();
        // 如果竞赛已进入“准备中”或更靠后的阶段，则认为报名已结束
        boolean isClosed = getCompetitionStatusPriority(comp.getStatus()) >= 4 || 
                          Competition.STATUS_CANCELLED.equals(comp.getStatus());
        
        if (!isClosed && comp.getRegEndTime() != null && now.isAfter(comp.getRegEndTime())) {
            isClosed = true;
        }
        response.setRegistrationClosed(isClosed);
        
        response.setRequirementDesc(tr.getRequirementDesc());
        response.setStatus(tr.getStatus());
        response.setCreateTime(tr.getCreateTime());

        if (tr.getRequiredTags() != null) {
            response.setRequiredTags(new java.util.ArrayList<>(tr.getRequiredTags()));
        } else {
            response.setRequiredTags(Collections.emptyList());
        }

        if (tr.getRequiredCapabilityEntities() != null && !tr.getRequiredCapabilityEntities().isEmpty()) {
            List<TagLiteDto> requiredCapabilities = unifiedTagService.toLiteDtos(tr.getRequiredCapabilityEntities());
            response.setRequiredCapabilities(requiredCapabilities);
            if (response.getRequiredTags() == null || response.getRequiredTags().isEmpty()) {
                response.setRequiredTags(requiredCapabilities.stream().map(TagLiteDto::getName).collect(Collectors.toList()));
            }
        } else {
            response.setRequiredCapabilities(Collections.emptyList());
        }

        return response;
    }

    private int getCompetitionStatusPriority(String status) {
        if (status == null) return 0;
        switch (status) {
            case Competition.STATUS_PUBLISHED: return 2;
            case Competition.STATUS_REGISTRATION: return 3;
            case Competition.STATUS_PREPARING: return 4;
            case Competition.STATUS_ONGOING: return 5;
            case Competition.STATUS_REVIEWING: return 6;
            case Competition.STATUS_RESULT_ANNOUNCED: return 7;
            case Competition.STATUS_ENDED: return 8;
            case Competition.STATUS_CANCELLED: return 9;
            default: return 0;
        }
    }

    private java.util.Set<ExpertTag> resolveTags(java.util.Collection<String> tagNames) {
        java.util.Set<ExpertTag> resolved = new java.util.LinkedHashSet<>();
        if (tagNames == null) {
            return resolved;
        }
        for (String rawTag : tagNames) {
            if (rawTag == null) {
                continue;
            }
            String tagName = rawTag.trim();
            if (tagName.isEmpty()) {
                continue;
            }
            ExpertTag tag = expertTagRepository.findByName(tagName).orElseGet(() -> {
                ExpertTag created = new ExpertTag();
                created.setName(tagName);
                created.setGroupName("技能");
                created.setDescription("由招募信息自动补录的技能标签");
                return expertTagRepository.save(created);
            });
            resolved.add(tag);
        }
        return resolved;
    }

    private java.util.Set<Tag> resolveCapabilities(java.util.Collection<Long> capabilityIds) {
        java.util.Set<Tag> resolved = new java.util.LinkedHashSet<>();
        if (capabilityIds == null) {
            return resolved;
        }
        for (Long capabilityId : capabilityIds) {
            if (capabilityId == null) {
                continue;
            }
            Tag capability = tagRepository.findById(capabilityId)
                    .filter(tag -> Tag.TYPE_CAPABILITY.equals(tag.getTagType()))
                    .filter(tag -> Tag.STATUS_ACTIVE.equals(tag.getStatus()))
                    .orElseThrow(() -> new RuntimeException("无效能力标签 ID: " + capabilityId));
            resolved.add(capability);
        }
        return resolved;
    }
}
