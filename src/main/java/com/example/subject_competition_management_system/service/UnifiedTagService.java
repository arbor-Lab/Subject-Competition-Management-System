package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.RedisConfig;
import com.example.subject_competition_management_system.dto.tag.DomainCapabilitiesUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.DomainWithCapabilitiesDto;
import com.example.subject_competition_management_system.dto.tag.ProfileTagsUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.ReviewDomainsUpdateRequest;
import com.example.subject_competition_management_system.dto.tag.TagBootstrapResponse;
import com.example.subject_competition_management_system.dto.tag.TagLiteDto;
import com.example.subject_competition_management_system.dto.tag.TagRequest;
import com.example.subject_competition_management_system.dto.tag.UserTagFactDto;
import com.example.subject_competition_management_system.dto.tag.UserTagProfileDto;
import com.example.subject_competition_management_system.entity.Tag;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.entity.UserTagFact;
import com.example.subject_competition_management_system.repository.TagRepository;
import com.example.subject_competition_management_system.repository.PeerEndorsementRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserTagFactRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UnifiedTagService {

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserTagFactRepository userTagFactRepository;

    @Autowired
    private PeerEndorsementRepository peerEndorsementRepository;

    @Transactional(readOnly = true)
    public TagBootstrapResponse getBootstrap() {
        TagBootstrapResponse response = new TagBootstrapResponse();

        List<Tag> domains = getActiveTagsByType(Tag.TYPE_DOMAIN);
        List<Tag> capabilities = getActiveTagsByType(Tag.TYPE_CAPABILITY);

        response.setDomains(toLiteDtos(domains));
        response.setCapabilities(toLiteDtos(capabilities));
        response.setDomainMappings(domains.stream()
                .map(this::toDomainMapping)
                .collect(Collectors.toList()));
        return response;
    }

    @Transactional(readOnly = true)
    public List<TagLiteDto> getDomains() {
        return toLiteDtos(getActiveTagsByType(Tag.TYPE_DOMAIN));
    }

    @Transactional(readOnly = true)
    public List<TagLiteDto> getCapabilities() {
        return toLiteDtos(getActiveTagsByType(Tag.TYPE_CAPABILITY));
    }

    @Transactional(readOnly = true)
    public UserTagProfileDto getUserTagProfile(String userId) {
        UserTagProfileDto profileDto = new UserTagProfileDto();
        List<UserTagFact> facts = userTagFactRepository.findByUserUid(userId);

        // 事实列表按经验值、置信度排序，前端展示时可以直接体现“更可信、更成熟”的标签。
        profileDto.setFacts(facts.stream()
                .sorted(Comparator.comparing((UserTagFact fact) -> safeInt(fact.getXp())).reversed()
                        .thenComparing((UserTagFact fact) -> safeDouble(fact.getConfidence())).reversed()
                        .thenComparing(UserTagFact::getId, Comparator.nullsLast(Long::compareTo)))
                .map(this::toFactDto)
                .collect(Collectors.toList()));

        // 同一能力可能来自用户自选、系统推断、背书等多种来源，这里收敛成前端“已选择”视图。
        Map<Long, UserTagFact> selectedFacts = facts.stream()
                .filter(fact -> fact.getCapability() != null)
                .filter(fact -> Boolean.TRUE.equals(fact.getSelected()) || UserTagFact.SOURCE_USER_SELECTED.equals(fact.getSource()))
                .collect(Collectors.toMap(
                        fact -> fact.getCapability().getId(),
                        fact -> fact,
                        this::pickHigherPriorityFact,
                        LinkedHashMap::new
                ));
        profileDto.setSelectedCapabilities(selectedFacts.values().stream()
                .map(UserTagFact::getCapability)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(Tag::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(Tag::getDisplayName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(this::toLiteDto)
                .collect(Collectors.toList()));

        profileDto.setVerifiedCapabilityIds(facts.stream()
                .filter(fact -> fact.getCapability() != null && Boolean.TRUE.equals(fact.getVerified()))
                .map(fact -> fact.getCapability().getId())
                .distinct()
                .collect(Collectors.toList()));

        // 推荐能力不与用户已显式选择的能力重复，避免前端出现重复标签。
        Map<Long, Tag> recommended = buildRecommendedCapabilities(facts, selectedFacts.keySet());
        profileDto.setRecommendedCapabilities(recommended.values().stream()
                .map(this::toLiteDto)
                .collect(Collectors.toList()));

        UserProfile userProfile = userProfileRepository.findByUserId(userId).orElse(null);
        if (userProfile != null && userProfile.getReviewDomains() != null) {
            profileDto.setReviewDomains(userProfile.getReviewDomains().stream()
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparing(Tag::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                            .thenComparing(Tag::getDisplayName, Comparator.nullsLast(String::compareToIgnoreCase)))
                    .map(this::toLiteDto)
                    .collect(Collectors.toList()));
        }

        return profileDto;
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_TEAMMATES, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_ADVISORS, allEntries = true),
            @CacheEvict(cacheNames = RedisConfig.CACHE_REC_COMPETITIONS, allEntries = true)
    })
    public UserTagProfileDto updateProfileTags(String userId, ProfileTagsUpdateRequest request) {
        User user = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        List<Long> requestedIds = sanitizeIds(request != null ? request.getSelectedCapabilityIds() : null);
        List<Tag> capabilities = resolveActiveTags(requestedIds, Tag.TYPE_CAPABILITY);

        // 用户每次提交都覆盖旧的“手动选择”结果，系统推断类事实则保留。
        userTagFactRepository.deleteByUserUidAndSource(userId, UserTagFact.SOURCE_USER_SELECTED);

        for (Tag capability : capabilities) {
            UserTagFact fact = new UserTagFact();
            fact.setUser(user);
            fact.setCapability(capability);
            fact.setSource(UserTagFact.SOURCE_USER_SELECTED);
            fact.setSelected(true);
            fact.setVerified(false);
            fact.setLevel(1);
            fact.setXp(0);
            fact.setConfidence(1.0);
            userTagFactRepository.save(fact);
        }

        return getUserTagProfile(userId);
    }

    @Transactional
    public UserTagProfileDto updateReviewDomains(String userId, ReviewDomainsUpdateRequest request) {
        User user = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        List<Long> requestedIds = sanitizeIds(request != null ? request.getReviewDomainIds() : null);
        List<Tag> domains = resolveActiveTags(requestedIds, Tag.TYPE_DOMAIN);

        UserProfile profile = userProfileRepository.findByUserId(userId).orElseGet(() -> {
            UserProfile created = new UserProfile();
            created.setUserId(userId);
            created.setUser(user);
            return created;
        });
        profile.setReviewDomains(new LinkedHashSet<>(domains));
        userProfileRepository.save(profile);

        return getUserTagProfile(userId);
    }

    @Transactional
    public TagLiteDto createDomain(TagRequest request) {
        return toLiteDto(saveTag(null, request, Tag.TYPE_DOMAIN));
    }

    @Transactional
    public TagLiteDto createCapability(TagRequest request) {
        return toLiteDto(saveTag(null, request, Tag.TYPE_CAPABILITY));
    }

    @Transactional
    public TagLiteDto updateDomain(Long id, TagRequest request) {
        return toLiteDto(saveTag(id, request, Tag.TYPE_DOMAIN));
    }

    @Transactional
    public TagLiteDto updateCapability(Long id, TagRequest request) {
        return toLiteDto(saveTag(id, request, Tag.TYPE_CAPABILITY));
    }

    @Transactional
    public DomainWithCapabilitiesDto updateDomainCapabilities(Long domainId, DomainCapabilitiesUpdateRequest request) {
        Tag domain = getTagByIdAndType(domainId, Tag.TYPE_DOMAIN);
        List<Long> capabilityIds = sanitizeIds(request != null ? request.getCapabilityIds() : null);
        List<Tag> capabilities = resolveActiveTags(capabilityIds, Tag.TYPE_CAPABILITY);
        domain.setCapabilityTags(new LinkedHashSet<>(capabilities));
        return toDomainMapping(tagRepository.save(domain));
    }

    @Transactional
    public void deactivateTag(Long id) {
        Tag tag = tagRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("标签不存在"));
        tag.setStatus(Tag.STATUS_INACTIVE);
        tagRepository.save(tag);
    }

    @Transactional(readOnly = true)
    public TagLiteDto toLiteDto(Tag tag) {
        if (tag == null) {
            return null;
        }
        TagLiteDto dto = new TagLiteDto();
        dto.setId(tag.getId());
        dto.setCode(tag.getCode());
        dto.setName(tag.getDisplayName());
        dto.setType(tag.getTagType());
        return dto;
    }

    @Transactional(readOnly = true)
    public List<TagLiteDto> toLiteDtos(Collection<Tag> tags) {
        if (tags == null) {
            return new ArrayList<>();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(Tag::getSortOrder, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(Tag::getDisplayName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(this::toLiteDto)
                .collect(Collectors.toList());
    }

    private List<Tag> getActiveTagsByType(String type) {
        return tagRepository.findAllByTagTypeAndStatusOrderBySortOrderAscNameZhAsc(type, Tag.STATUS_ACTIVE);
    }

    private DomainWithCapabilitiesDto toDomainMapping(Tag domain) {
        DomainWithCapabilitiesDto dto = new DomainWithCapabilitiesDto();
        dto.setDomain(toLiteDto(domain));
        dto.setCapabilities(toLiteDtos(domain.getCapabilityTags().stream()
                .filter(tag -> Tag.STATUS_ACTIVE.equals(tag.getStatus()))
                .collect(Collectors.toList())));
        return dto;
    }

    private Tag saveTag(Long id, TagRequest request, String type) {
        Tag tag = id != null
                ? getTagByIdAndType(id, type)
                : new Tag();
        String normalizedNameZh = normalizeRequired(request != null ? request.getNameZh() : null, "标签中文名不能为空");
        String normalizedCode = normalizeCode(request, normalizedNameZh);

        tagRepository.findByCode(normalizedCode)
                .filter(existing -> !Objects.equals(existing.getId(), id))
                .ifPresent(existing -> {
                    throw new RuntimeException("标签编码已存在: " + normalizedCode);
                });
        tagRepository.findByNameZhIgnoreCase(normalizedNameZh)
                .filter(existing -> !Objects.equals(existing.getId(), id))
                .ifPresent(existing -> {
                    throw new RuntimeException("标签名称已存在: " + normalizedNameZh);
                });

        tag.setCode(normalizedCode);
        tag.setNameZh(normalizedNameZh);
        tag.setNameEn(normalizeOptional(request != null ? request.getNameEn() : null));
        tag.setDescription(normalizeOptional(request != null ? request.getDescription() : null));
        tag.setSortOrder(request != null && request.getSortOrder() != null ? request.getSortOrder() : 0);
        tag.setTagType(type);
        tag.setStatus(Tag.STATUS_ACTIVE);
        if (tag.getCapabilityTags() == null) {
            tag.setCapabilityTags(new LinkedHashSet<>());
        }
        return tagRepository.save(tag);
    }

    private Tag getTagByIdAndType(Long id, String type) {
        Tag tag = tagRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("标签不存在"));
        if (!type.equals(tag.getTagType())) {
            throw new RuntimeException("标签类型不匹配");
        }
        return tag;
    }

    private List<Tag> resolveActiveTags(List<Long> ids, String type) {
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        // 先批量查询，再按请求顺序回填，既能校验合法性，也能保留前端提交的排序意图。
        Map<Long, Tag> tagsById = tagRepository.findByIdIn(ids).stream()
                .filter(tag -> type.equals(tag.getTagType()))
                .filter(tag -> Tag.STATUS_ACTIVE.equals(tag.getStatus()))
                .collect(Collectors.toMap(Tag::getId, tag -> tag));
        List<Tag> resolved = new ArrayList<>();
        for (Long id : ids) {
            Tag tag = tagsById.get(id);
            if (tag == null) {
                throw new RuntimeException("无效标签 ID: " + id);
            }
            resolved.add(tag);
        }
        return resolved;
    }

    private List<Long> sanitizeIds(List<Long> ids) {
        if (ids == null) {
            return new ArrayList<>();
        }
        return ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    private UserTagFactDto toFactDto(UserTagFact fact) {
        UserTagFactDto dto = new UserTagFactDto();
        dto.setTag(toLiteDto(fact.getCapability()));
        dto.setSource(fact.getSource());
        dto.setSelected(fact.getSelected());
        dto.setVerified(fact.getVerified());
        dto.setXp(fact.getXp());
        dto.setLevel(fact.getLevel());
        dto.setConfidence(fact.getConfidence());
        dto.setEndorsementCount(resolveEndorsementCount(fact));
        return dto;
    }

    private Map<Long, Tag> buildRecommendedCapabilities(List<UserTagFact> facts, Set<Long> selectedIds) {
        LinkedHashMap<Long, Tag> recommended = new LinkedHashMap<>();

        // 第一层推荐直接使用已有事实数据，优先采用高置信度或高经验值的候选能力。
        facts.stream()
                .filter(fact -> fact.getCapability() != null)
                .filter(fact -> !Tag.STATUS_INACTIVE.equals(fact.getCapability().getStatus()))
                .filter(fact -> !selectedIds.contains(fact.getCapability().getId()))
                .filter(fact -> UserTagFact.SOURCE_SYSTEM_INFERRED.equals(fact.getSource())
                        || UserTagFact.SOURCE_AI_AUTO.equals(fact.getSource())
                        || UserTagFact.SOURCE_AWARD_GRANTED.equals(fact.getSource())
                        || UserTagFact.SOURCE_ENDORSED.equals(fact.getSource())
                        || safeDouble(fact.getConfidence()) >= 0.7)
                .sorted(Comparator.comparing((UserTagFact fact) -> safeDouble(fact.getConfidence())).reversed()
                        .thenComparing((UserTagFact fact) -> safeInt(fact.getXp())).reversed())
                .forEach(fact -> recommended.putIfAbsent(fact.getCapability().getId(), fact.getCapability()));

        if (recommended.isEmpty()) {
            // 如果事实数据太少，则退化到“同领域能力补全”，至少给前端一个可用推荐集合。
            Set<Long> seedCapabilityIds = facts.stream()
                    .filter(fact -> fact.getCapability() != null)
                    .filter(fact -> Boolean.TRUE.equals(fact.getSelected()) || Boolean.TRUE.equals(fact.getVerified()))
                    .map(fact -> fact.getCapability().getId())
                    .collect(Collectors.toSet());
            for (Tag domain : getActiveTagsByType(Tag.TYPE_DOMAIN)) {
                boolean matchedDomain = domain.getCapabilityTags().stream()
                        .map(Tag::getId)
                        .anyMatch(seedCapabilityIds::contains);
                if (!matchedDomain) {
                    continue;
                }
                domain.getCapabilityTags().stream()
                        .filter(tag -> !selectedIds.contains(tag.getId()))
                        .forEach(tag -> recommended.putIfAbsent(tag.getId(), tag));
            }
        }

        return recommended;
    }

    private UserTagFact pickHigherPriorityFact(UserTagFact left, UserTagFact right) {
        // 合并重复能力事实时，优先保留经验值更高、置信度更高、已验证的那条。
        if (safeInt(left.getXp()) != safeInt(right.getXp())) {
            return safeInt(left.getXp()) >= safeInt(right.getXp()) ? left : right;
        }
        if (safeDouble(left.getConfidence()) != safeDouble(right.getConfidence())) {
            return safeDouble(left.getConfidence()) >= safeDouble(right.getConfidence()) ? left : right;
        }
        return Boolean.TRUE.equals(left.getVerified()) ? left : right;
    }

    private int resolveEndorsementCount(UserTagFact fact) {
        if (fact == null || fact.getCapability() == null || fact.getUser() == null) {
            return 0;
        }
        return peerEndorsementRepository.countEndorsementsBySkill(fact.getUser().getUid()).stream()
                .filter(row -> row != null && row.length >= 2)
                .filter(row -> Objects.equals(fact.getCapability().getDisplayName(), row[0]))
                .map(row -> row[1] instanceof Number ? ((Number) row[1]).intValue() : 0)
                .findFirst()
                .orElse(0);
    }

    private String normalizeRequired(String value, String message) {
        String normalized = normalizeOptional(value);
        if (normalized == null) {
            throw new RuntimeException(message);
        }
        return normalized;
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeCode(TagRequest request, String defaultName) {
        String raw = normalizeOptional(request != null ? request.getCode() : null);
        String base = raw != null ? raw : defaultName;
        return base.trim()
                .replaceAll("[^A-Za-z0-9\\u4e00-\\u9fa5]+", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_|_$", "")
                .toUpperCase(Locale.ROOT);
    }

    private int safeInt(Integer value) {
        return value != null ? value : 0;
    }

    private double safeDouble(Double value) {
        return value != null ? value : 0.0;
    }
}
