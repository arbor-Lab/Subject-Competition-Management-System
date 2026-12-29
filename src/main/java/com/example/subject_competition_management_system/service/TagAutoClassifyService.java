package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.RedisConfig;
import com.example.subject_competition_management_system.config.TagAutoClassifyProperties;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyRequest;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyResponse;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyResponse;
import com.example.subject_competition_management_system.dto.tag.TagClassifyContextType;
import com.example.subject_competition_management_system.dto.tag.TagClassifyDecision;
import com.example.subject_competition_management_system.entity.Competition;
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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TagAutoClassifyService {

    private static final Logger log = LoggerFactory.getLogger(TagAutoClassifyService.class);

    private final TagRepository tagRepository;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final TagAutoClassifyProperties properties;
    private final UserRepository userRepository;
    private final UserTagFactRepository userTagFactRepository;
    private final CompetitionRepository competitionRepository;
    private final WorkRepository workRepository;
    private final TeamMemberRepository teamMemberRepository;
    private CacheManager cacheManager;

    public TagAutoClassifyService(TagRepository tagRepository,
                                  LlmClient llmClient,
                                  ObjectMapper objectMapper,
                                  TagAutoClassifyProperties properties,
                                  UserRepository userRepository,
                                  UserTagFactRepository userTagFactRepository,
                                  CompetitionRepository competitionRepository,
                                  WorkRepository workRepository,
                                  TeamMemberRepository teamMemberRepository) {
        this.tagRepository = tagRepository;
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.userRepository = userRepository;
        this.userTagFactRepository = userTagFactRepository;
        this.competitionRepository = competitionRepository;
        this.workRepository = workRepository;
        this.teamMemberRepository = teamMemberRepository;
    }

    @Autowired(required = false)
    public void setCacheManager(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    @Transactional(readOnly = true)
    public TagAutoClassifyResponse classify(String text, TagClassifyContextType contextType) {
        if (text == null || text.isBlank() || contextType == null) {
            log.warn("Tag auto-classify skipped due to blank text or missing contextType");
            return TagAutoClassifyResponse.emptyDegraded();
        }

        TagCatalog catalog = loadActiveCatalog();
        if (catalog.domainsByCode.isEmpty()) {
            log.warn("Tag auto-classify skipped because no ACTIVE domain tags were found");
            return TagAutoClassifyResponse.emptyDegraded();
        }

        return classifyWithCatalog(text.trim(), contextType, catalog);
    }

    @Transactional
    public TagAutoClassifyApplyResponse classifyAndApply(TagAutoClassifyApplyRequest request, OperatorContext operator) {
        if (operator == null || operator.uid() == null || operator.uid().isBlank()) {
            throw new AccessDeniedException("未认证或无权对目标资源应用自动归类标签");
        }
        if (request == null || request.getText() == null || request.getText().isBlank() || request.getContextType() == null) {
            throw new IllegalArgumentException("待归类文本与上下文类型不能为空");
        }

        AuthorizedTarget target = resolveAndAuthorizeTarget(request.getContextType(), request.getTargetId(), operator);

        TagCatalog catalog = loadActiveCatalog();
        if (catalog.domainsByCode.isEmpty()) {
            log.warn("Tag auto-classify apply skipped because no ACTIVE domain tags were found");
            return TagAutoClassifyApplyResponse.from(TagAutoClassifyResponse.emptyDegraded(), false, null, target.resolvedTargetId());
        }

        TagAutoClassifyResponse suggestion = classifyWithCatalog(request.getText().trim(), request.getContextType(), catalog);

        boolean shouldApply = suggestion.getDecision() == TagClassifyDecision.AUTO_APPLY
                || (suggestion.getDecision() == TagClassifyDecision.PENDING_CONFIRM && request.isConfirmed());

        if (!shouldApply || suggestion.isDegraded() || suggestion.getDomainCode() == null) {
            return TagAutoClassifyApplyResponse.from(suggestion, false, null, target.resolvedTargetId());
        }

        Tag domainTag = catalog.domainsByCode.get(suggestion.getDomainCode());
        if (domainTag == null) {
            return TagAutoClassifyApplyResponse.from(suggestion, false, null, target.resolvedTargetId());
        }
        List<Tag> capabilityTags = suggestion.getCapabilityCodes().stream()
                .map(catalog.capabilitiesByCode::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        boolean applied = persistClassification(target, domainTag, capabilityTags, suggestion.getConfidence());
        if (applied) {
            evictCachesAfterApply(target.contextType());
        }

        return TagAutoClassifyApplyResponse.from(
                suggestion,
                applied,
                applied ? UserTagFact.SOURCE_AI_AUTO : null,
                target.resolvedTargetId()
        );
    }

    private TagAutoClassifyResponse classifyWithCatalog(String text, TagClassifyContextType contextType, TagCatalog catalog) {
        List<LlmClient.PromptMessage> messages = buildPromptMessages(text, contextType, catalog);
        LlmClient.CompletionOptions options = LlmClient.CompletionOptions.json(
                properties.getModel(),
                properties.getTemperature()
        );

        LlmClient.CompletionResult completion;
        try {
            completion = llmClient.complete(messages, options);
        } catch (Exception ex) {
            log.warn("Tag auto-classify LLM call failed, degrading to empty result: {}", ex.getMessage());
            return TagAutoClassifyResponse.emptyDegraded();
        }

        if (completion == null || completion.degraded() || completion.content() == null || completion.content().isBlank()) {
            log.warn("Tag auto-classify degraded because LLM returned unavailable/empty result: {}",
                    completion != null ? completion.warning() : "null completion");
            return TagAutoClassifyResponse.emptyDegraded();
        }

        return parseAndValidateResponse(completion.content(), catalog);
    }

    private TagCatalog loadActiveCatalog() {
        List<Tag> activeDomains = tagRepository.findActiveByTagTypeWithCapabilities(Tag.TYPE_DOMAIN, Tag.STATUS_ACTIVE);
        List<Tag> activeCapabilities = tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(
                Tag.TYPE_CAPABILITY, Tag.STATUS_ACTIVE
        );

        Map<String, Tag> capabilitiesByCode = new LinkedHashMap<>();
        Map<String, String> capabilityCodeByUpper = new LinkedHashMap<>();
        for (Tag capability : activeCapabilities) {
            if (capability == null || capability.getCode() == null || !Tag.STATUS_ACTIVE.equals(capability.getStatus())) {
                continue;
            }
            capabilitiesByCode.put(capability.getCode(), capability);
            capabilityCodeByUpper.put(capability.getCode().toUpperCase(Locale.ROOT), capability.getCode());
        }

        Map<String, Tag> domainsByCode = new LinkedHashMap<>();
        Map<String, String> domainCodeByUpper = new LinkedHashMap<>();
        Map<String, Set<String>> domainAllowedCapabilityCodes = new LinkedHashMap<>();

        for (Tag domain : activeDomains) {
            if (domain == null || domain.getCode() == null || !Tag.STATUS_ACTIVE.equals(domain.getStatus())) {
                continue;
            }
            domainsByCode.put(domain.getCode(), domain);
            domainCodeByUpper.put(domain.getCode().toUpperCase(Locale.ROOT), domain.getCode());

            Set<String> allowed = new LinkedHashSet<>();
            if (domain.getCapabilityTags() != null) {
                for (Tag cap : domain.getCapabilityTags()) {
                    if (cap != null
                            && cap.getCode() != null
                            && Tag.STATUS_ACTIVE.equals(cap.getStatus())
                            && capabilitiesByCode.containsKey(cap.getCode())) {
                        allowed.add(cap.getCode());
                    }
                }
            }
            domainAllowedCapabilityCodes.put(domain.getCode(), allowed);
        }

        return new TagCatalog(
                domainsByCode,
                domainCodeByUpper,
                capabilitiesByCode,
                capabilityCodeByUpper,
                domainAllowedCapabilityCodes
        );
    }

    private List<LlmClient.PromptMessage> buildPromptMessages(String text,
                                                              TagClassifyContextType contextType,
                                                              TagCatalog catalog) {
        String systemPrompt = """
                你是 SCMS（学科竞赛管理系统）的标签自动归类助手。
                请严格遵守以下规则：
                1. 只能从给定的 ACTIVE 标签目录中选择 1 个最匹配的领域标签（domainCode）和若干最匹配的技能标签（capabilityCodes）。
                2. 严禁自创任何新标签编码，必须完全使用给定目录中的 code。
                3. 所选的 capabilityCodes 必须全部属于所选 domainCode 关联的技能集合，禁止跨领域选择技能。
                4. 给出 0.0 到 1.0 之间的置信度 confidence 与简短中文归类理由 reason；若文本信息不足，请给出低置信度（如小于 0.5）。
                5. 只输出合法的 JSON 对象，不要包含 Markdown 代码块或任何额外文本，格式严格为：
                {"domainCode":"...","capabilityCodes":["..."],"confidence":0.85,"reason":"..."}
                """.trim();

        StringBuilder userBuilder = new StringBuilder();
        userBuilder.append("上下文类型：").append(contextType.name()).append('\n');
        userBuilder.append("可选领域及关联技能目录（仅限以下 ACTIVE 标签）：\n");
        for (Tag domain : catalog.domainsByCode.values()) {
            userBuilder.append("- 领域 code=").append(domain.getCode())
                    .append("，名称=").append(domain.getDisplayName());
            if (domain.getDescription() != null && !domain.getDescription().isBlank()) {
                userBuilder.append("，说明=").append(domain.getDescription());
            }
            Set<String> allowedCaps = catalog.domainAllowedCapabilityCodes.getOrDefault(domain.getCode(), Set.of());
            userBuilder.append("；关联技能=[");
            String capList = allowedCaps.stream()
                    .map(catalog.capabilitiesByCode::get)
                    .filter(Objects::nonNull)
                    .map(cap -> cap.getCode() + "(" + cap.getDisplayName() + ")")
                    .collect(Collectors.joining(", "));
            userBuilder.append(capList).append("]\n");
        }
        userBuilder.append("\n待归类文本：\n").append(text);

        return List.of(
                new LlmClient.PromptMessage("system", systemPrompt),
                new LlmClient.PromptMessage("user", userBuilder.toString())
        );
    }

    private TagAutoClassifyResponse parseAndValidateResponse(String rawContent, TagCatalog catalog) {
        String cleaned = stripMarkdownJsonFence(rawContent);
        JsonNode root;
        try {
            root = objectMapper.readTree(cleaned);
        } catch (Exception ex) {
            log.warn("Tag auto-classify JSON parse failed, degrading to empty result: {}", ex.getMessage());
            return TagAutoClassifyResponse.emptyDegraded();
        }

        if (root == null || !root.isObject()) {
            log.warn("Tag auto-classify expected JSON object, got: {}", root != null ? root.getNodeType() : "null");
            return TagAutoClassifyResponse.emptyDegraded();
        }

        JsonNode domainNode = root.get("domainCode");
        String rawDomainCode = domainNode != null && domainNode.isTextual() ? domainNode.asText().trim() : null;
        if (rawDomainCode == null || rawDomainCode.isEmpty()) {
            log.warn("Tag auto-classify missing valid domainCode, degrading to empty result");
            return TagAutoClassifyResponse.emptyDegraded();
        }

        String canonicalDomainCode = catalog.domainCodeByUpper.get(rawDomainCode.toUpperCase(Locale.ROOT));
        if (canonicalDomainCode == null) {
            log.warn("Tag auto-classify rejected unknown or inactive domainCode: {}", rawDomainCode);
            return TagAutoClassifyResponse.emptyDegraded();
        }

        JsonNode confidenceNode = root.get("confidence");
        if (confidenceNode == null || !confidenceNode.isNumber()) {
            log.warn("Tag auto-classify missing numeric confidence, degrading to empty result");
            return TagAutoClassifyResponse.emptyDegraded();
        }
        double confidence = confidenceNode.asDouble();
        if (Double.isNaN(confidence) || Double.isInfinite(confidence)) {
            log.warn("Tag auto-classify received invalid confidence: {}", confidence);
            return TagAutoClassifyResponse.emptyDegraded();
        }
        confidence = Math.max(0.0, Math.min(1.0, confidence));

        Set<String> allowedCaps = catalog.domainAllowedCapabilityCodes.getOrDefault(canonicalDomainCode, Set.of());
        Set<String> validCapabilityCodes = new LinkedHashSet<>();
        List<String> filteredOutCaps = new ArrayList<>();

        JsonNode capabilitiesNode = root.get("capabilityCodes");
        if (capabilitiesNode != null && !capabilitiesNode.isNull()) {
            if (!capabilitiesNode.isArray()) {
                log.warn("Tag auto-classify capabilityCodes is not an array, degrading to empty result");
                return TagAutoClassifyResponse.emptyDegraded();
            }
            for (JsonNode capNode : capabilitiesNode) {
                if (capNode == null || !capNode.isTextual()) {
                    continue;
                }
                String rawCapCode = capNode.asText().trim();
                if (rawCapCode.isEmpty()) {
                    continue;
                }
                String canonicalCapCode = catalog.capabilityCodeByUpper.get(rawCapCode.toUpperCase(Locale.ROOT));
                if (canonicalCapCode != null && allowedCaps.contains(canonicalCapCode)) {
                    validCapabilityCodes.add(canonicalCapCode);
                } else {
                    filteredOutCaps.add(rawCapCode);
                }
            }
        }

        if (!filteredOutCaps.isEmpty()) {
            log.info("Tag auto-classify filtered out-of-domain or invalid capability codes for domain {}: {}",
                    canonicalDomainCode, filteredOutCaps);
        }

        String reason = "";
        JsonNode reasonNode = root.get("reason");
        if (reasonNode != null && reasonNode.isTextual()) {
            reason = reasonNode.asText().trim();
        }

        TagAutoClassifyResponse response = new TagAutoClassifyResponse();
        response.setDomainCode(canonicalDomainCode);
        response.setCapabilityCodes(new ArrayList<>(validCapabilityCodes));
        response.setConfidence(confidence);
        response.setReason(reason);
        response.setDecision(resolveDecision(confidence));
        response.setDegraded(false);
        return response;
    }

    private TagClassifyDecision resolveDecision(double confidence) {
        if (confidence >= properties.getAutoApplyThreshold()) {
            return TagClassifyDecision.AUTO_APPLY;
        }
        if (confidence >= properties.getConfirmThreshold()) {
            return TagClassifyDecision.PENDING_CONFIRM;
        }
        return TagClassifyDecision.IGNORED;
    }

    private AuthorizedTarget resolveAndAuthorizeTarget(TagClassifyContextType contextType,
                                                       String requestedTargetId,
                                                       OperatorContext operator) {
        String normalized = requestedTargetId != null ? requestedTargetId.trim() : "";
        return switch (contextType) {
            case USER_PROFILE -> {
                String targetUid = normalized.isEmpty() ? operator.uid() : normalized;
                if (targetUid == null || targetUid.isBlank()) {
                    throw new IllegalArgumentException("用户UID不能为空");
                }
                if (!targetUid.equals(operator.uid()) && !operator.isAdmin()) {
                    throw new AccessDeniedException("无权修改其他用户的自动归类标签");
                }
                User user = userRepository.findByUid(targetUid)
                        .orElseThrow(() -> new ResourceNotFoundException("用户不存在: " + targetUid));
                if (operator.isDeptAdmin() && !operator.isSuperAdmin() && !targetUid.equals(operator.uid())) {
                    if (!canDeptAdminModifyUser(user, operator.departmentId())) {
                        throw new AccessDeniedException("无权修改非本学院用户或系统管理员的自动归类标签");
                    }
                }
                yield AuthorizedTarget.forUser(targetUid, user);
            }
            case COMPETITION -> {
                if (!operator.isAdmin() && !operator.isTeacher()) {
                    throw new AccessDeniedException("无权对竞赛应用自动归类标签");
                }
                Long competitionId = parsePositiveLongId(normalized, "竞赛ID");
                Competition competition = competitionRepository.findById(competitionId)
                        .orElseThrow(() -> new ResourceNotFoundException("竞赛不存在: " + competitionId));
                if (operator.isDeptAdmin() && !operator.isSuperAdmin()) {
                    Long deptId = operator.departmentId();
                    if (deptId == null
                            || competition.getDepartment() == null
                            || !Objects.equals(competition.getDepartment().getId(), deptId)) {
                        throw new AccessDeniedException("无权对其他学院的竞赛应用自动归类标签");
                    }
                }
                yield AuthorizedTarget.forCompetition(String.valueOf(competitionId), competition);
            }
            case WORK -> {
                Long workId = parsePositiveLongId(normalized, "作品ID");
                Work work = workRepository.findById(workId)
                        .orElseThrow(() -> new ResourceNotFoundException("作品不存在: " + workId));
                if (!canModifyWork(work, operator)) {
                    throw new AccessDeniedException("仅作品所属队伍成员、教师或管理员可对该作品应用自动归类标签");
                }
                yield AuthorizedTarget.forWork(String.valueOf(workId), work);
            }
        };
    }

    private boolean canDeptAdminModifyUser(User targetUser, Long operatorDeptId) {
        if (targetUser == null || operatorDeptId == null) {
            return false;
        }
        boolean targetIsSuperAdmin = targetUser.getRoles() != null && targetUser.getRoles().stream()
                .filter(Objects::nonNull)
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getRoleCode()));
        if (targetIsSuperAdmin) {
            return false;
        }
        UserProfile profile = targetUser.getProfile();
        return profile != null
                && profile.getDepartment() != null
                && Objects.equals(profile.getDepartment().getId(), operatorDeptId);
    }

    private boolean canModifyWork(Work work, OperatorContext operator) {
        if (operator.isSuperAdmin() || operator.isTeacher()) {
            return true;
        }
        if (operator.isDeptAdmin()) {
            Long deptId = operator.departmentId();
            Competition competition = work.getCompetition();
            if (deptId != null
                    && competition != null
                    && competition.getDepartment() != null
                    && Objects.equals(competition.getDepartment().getId(), deptId)) {
                return true;
            }
        }
        return isWorkTeamMember(work, operator.uid());
    }

    private boolean isWorkTeamMember(Work work, String operatorUid) {
        if (work == null || work.getTeam() == null || operatorUid == null || operatorUid.isBlank()) {
            return false;
        }
        Team team = work.getTeam();
        if (team.getId() != null && teamMemberRepository.findByTeamIdAndUserUid(team.getId(), operatorUid).isPresent()) {
            return true;
        }
        User captain = team.getCaptain();
        if (captain != null && operatorUid.equals(captain.getUid())) {
            return true;
        }
        if (team.getMembers() != null) {
            return team.getMembers().stream()
                    .filter(Objects::nonNull)
                    .map(TeamMember::getUser)
                    .filter(Objects::nonNull)
                    .anyMatch(user -> operatorUid.equals(user.getUid()));
        }
        return false;
    }

    private boolean persistClassification(AuthorizedTarget target,
                                          Tag domainTag,
                                          List<Tag> capabilityTags,
                                          double confidence) {
        return switch (target.contextType()) {
            case USER_PROFILE -> persistUserProfileTags(target.user(), domainTag, capabilityTags, confidence);
            case COMPETITION -> persistCompetitionTags(target.competition(), domainTag, capabilityTags, confidence);
            case WORK -> persistWorkTags(target.work(), domainTag, capabilityTags, confidence);
        };
    }

    private boolean persistUserProfileTags(User user, Tag domainTag, List<Tag> capabilityTags, double confidence) {
        if (capabilityTags == null || capabilityTags.isEmpty()) {
            return false;
        }
        String userUid = user.getUid();
        LocalDateTime now = LocalDateTime.now();
        for (Tag capability : capabilityTags) {
            UserTagFact fact = userTagFactRepository
                    .findByUserUidAndCapabilityIdAndSource(userUid, capability.getId(), UserTagFact.SOURCE_AI_AUTO)
                    .orElseGet(UserTagFact::new);
            if (fact.getId() == null) {
                fact.setUser(user);
                fact.setCapability(capability);
                fact.setSource(UserTagFact.SOURCE_AI_AUTO);
                fact.setSelected(false);
                fact.setVerified(false);
                fact.setLevel(1);
                fact.setXp(0);
            }
            fact.setConfidence(confidence);
            fact.setEvidenceType("AI_AUTO_CLASSIFY");
            fact.setEvidenceId(domainTag.getCode());
            fact.setLastEvidenceTime(now);
            userTagFactRepository.save(fact);
        }
        return true;
    }

    private boolean persistCompetitionTags(Competition competition, Tag domainTag, List<Tag> capabilityTags, double confidence) {
        if (competition.getDomainTags() == null) {
            competition.setDomainTags(new LinkedHashSet<>());
        }
        competition.getDomainTags().add(domainTag);
        if (competition.getCapabilityTags() == null) {
            competition.setCapabilityTags(new LinkedHashSet<>());
        }
        if (capabilityTags != null && !capabilityTags.isEmpty()) {
            competition.getCapabilityTags().addAll(capabilityTags);
        }
        competition.setTagSource(UserTagFact.SOURCE_AI_AUTO);
        competition.setTagConfidence(confidence);
        competitionRepository.save(competition);
        return true;
    }

    private boolean persistWorkTags(Work work, Tag domainTag, List<Tag> capabilityTags, double confidence) {
        boolean domainChanged = !Objects.equals(work.getDomainTag(), domainTag);
        work.setDomainTag(domainTag);
        if (work.getCapabilityTags() == null) {
            work.setCapabilityTags(new LinkedHashSet<>());
        }
        // Work 是单领域实体：领域变更或新归类含技能时按新归类覆盖，避免残留跨领域旧技能；同领域且本次无技能时保留既有同域技能。
        if (domainChanged || (capabilityTags != null && !capabilityTags.isEmpty())) {
            work.getCapabilityTags().clear();
            if (capabilityTags != null) {
                work.getCapabilityTags().addAll(capabilityTags);
            }
        }
        work.setTagSource(UserTagFact.SOURCE_AI_AUTO);
        work.setTagConfidence(confidence);
        workRepository.save(work);
        return true;
    }

    private void evictCachesAfterApply(TagClassifyContextType contextType) {
        if (cacheManager == null || contextType == null) {
            return;
        }
        switch (contextType) {
            case USER_PROFILE -> {
                evictCache(RedisConfig.CACHE_REC_TEAMMATES);
                evictCache(RedisConfig.CACHE_REC_ADVISORS);
                evictCache(RedisConfig.CACHE_REC_COMPETITIONS);
            }
            case COMPETITION -> {
                evictCache(RedisConfig.CACHE_COMPETITIONS);
                evictCache(RedisConfig.CACHE_ACTIVE_COMPETITIONS);
                evictCache(RedisConfig.CACHE_REC_COMPETITIONS);
                evictCache(RedisConfig.CACHE_REC_ADVISORS);
            }
            case WORK -> {
                // 作品实体当前未接入读缓存，无需额外清理。
            }
        }
    }

    private void evictCache(String cacheName) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.clear();
        }
    }

    private Long parsePositiveLongId(String rawId, String label) {
        if (rawId == null || rawId.isBlank()) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        try {
            long parsed = Long.parseLong(rawId);
            if (parsed <= 0) {
                throw new IllegalArgumentException(label + "必须为正整数: " + rawId);
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + "格式非法: " + rawId);
        }
    }

    private String stripMarkdownJsonFence(String content) {
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return trimmed;
    }

    public record OperatorContext(String uid, Set<String> roles, Long departmentId) {
        public OperatorContext {
            roles = roles != null ? Collections.unmodifiableSet(new LinkedHashSet<>(roles)) : Set.of();
        }

        public static OperatorContext of(String uid, Collection<String> roles) {
            return new OperatorContext(uid, roles != null ? new LinkedHashSet<>(roles) : Set.of(), null);
        }

        public static OperatorContext of(String uid, Collection<String> roles, Long departmentId) {
            return new OperatorContext(uid, roles != null ? new LinkedHashSet<>(roles) : Set.of(), departmentId);
        }

        public boolean hasRole(String roleCode) {
            return roles.contains(roleCode);
        }

        public boolean isSuperAdmin() {
            return hasRole("ROLE_ADMIN");
        }

        public boolean isDeptAdmin() {
            return hasRole("ROLE_DEPT_ADMIN");
        }

        public boolean isAdmin() {
            return isSuperAdmin() || isDeptAdmin();
        }

        public boolean isTeacher() {
            return hasRole("ROLE_TEACHER");
        }
    }

    private record AuthorizedTarget(
            TagClassifyContextType contextType,
            String resolvedTargetId,
            User user,
            Competition competition,
            Work work
    ) {
        static AuthorizedTarget forUser(String targetId, User user) {
            return new AuthorizedTarget(TagClassifyContextType.USER_PROFILE, targetId, user, null, null);
        }

        static AuthorizedTarget forCompetition(String targetId, Competition competition) {
            return new AuthorizedTarget(TagClassifyContextType.COMPETITION, targetId, null, competition, null);
        }

        static AuthorizedTarget forWork(String targetId, Work work) {
            return new AuthorizedTarget(TagClassifyContextType.WORK, targetId, null, null, work);
        }
    }

    private record TagCatalog(
            Map<String, Tag> domainsByCode,
            Map<String, String> domainCodeByUpper,
            Map<String, Tag> capabilitiesByCode,
            Map<String, String> capabilityCodeByUpper,
            Map<String, Set<String>> domainAllowedCapabilityCodes
    ) {
    }
}
