package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.user.FriendRequestResponse;
import com.example.subject_competition_management_system.dto.user.UserPublicProfileResponse;
import com.example.subject_competition_management_system.entity.Friendship;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.FriendshipRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.Set;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class FriendService {

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private UnifiedTagService unifiedTagService;

    @Transactional
    public void sendFriendRequest(String requesterId, String addresseeId, String message) {
        if (requesterId.equals(addresseeId)) {
            throw new RuntimeException("不能添加自己为好友");
        }

        User requester = userRepository.findByUid(requesterId)
                .orElseThrow(() -> new RuntimeException("申请人不存在"));
        User addressee = userRepository.findByUid(addresseeId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 检查是否已经是好友
        Optional<Friendship> existing = friendshipRepository.findFriendshipBetween(requesterId, addresseeId);
        if (existing.isPresent()) {
            Friendship f = existing.get();
            if ("ACCEPTED".equals(f.getStatus())) {
                throw new RuntimeException("你们已经是好友了");
            }
            
            // 如果我之前被拒绝了，现在重新申请，更新状态为 PENDING
            if ("REJECTED".equals(f.getStatus()) && f.getRequester().getUid().equals(requesterId)) {
                f.setStatus("PENDING");
                f.setMessage(message != null ? message : "我想加你为好友");
                f.setCreateTime(java.time.LocalDateTime.now());
                friendshipRepository.save(f);
                
                sendRequestNotification(requester, addresseeId);
                return;
            }
            
            // 如果对方之前被我拒绝了，现在我主动加他，直接同意（WeChat 逻辑：主动加被拒绝的人直接成功）
            if ("REJECTED".equals(f.getStatus()) && f.getAddressee().getUid().equals(requesterId)) {
                f.setStatus("ACCEPTED");
                f.setCreateTime(java.time.LocalDateTime.now());
                friendshipRepository.save(f);
                
                sendAcceptNotification(requester, f.getRequester().getUid());
                sendAcceptNotification(f.getRequester(), requesterId);
                return;
            }

            // 如果对方已经给我发了申请（PENDING），直接同意并互相通知
            if ("PENDING".equals(f.getStatus()) && f.getAddressee().getUid().equals(requesterId)) {
                f.setStatus("ACCEPTED");
                friendshipRepository.save(f);
                
                sendAcceptNotification(requester, f.getRequester().getUid());
                sendAcceptNotification(f.getRequester(), requesterId);
                return;
            }

            throw new RuntimeException("好友申请已发送，请耐心等待对方通过");
        }

        // 新申请
        Friendship friendship = new Friendship();
        friendship.setRequester(requester);
        friendship.setAddressee(addressee);
        friendship.setStatus("PENDING");
        friendship.setMessage(message != null && !message.trim().isEmpty() ? message : "我想加你为好友");
        friendshipRepository.save(friendship);

        sendRequestNotification(requester, addresseeId);
    }

    private void sendRequestNotification(User requester, String addresseeId) {
        notificationService.sendNotification(
                addresseeId,
                "FRIEND_REQUEST",
                "新好友请求",
                UserNameUtils.resolveDisplayName(requester) + " 向您发送了好友请求。"
        );
    }

    private void sendAcceptNotification(User acceptor, String requesterId) {
        notificationService.sendNotification(
                requesterId,
                "FRIEND",
                "好友请求已通过",
                UserNameUtils.resolveDisplayName(acceptor) + " 接受了您的好友请求。"
        );
    }

    private void sendRejectNotification(User rejector, String requesterId) {
        notificationService.sendNotification(
                requesterId,
                "FRIEND",
                "好友请求被拒绝",
                UserNameUtils.resolveDisplayName(rejector) + " 拒绝了您的好友请求。"
        );
    }

    @Transactional
    public void respondToRequest(Long friendshipId, String userId, boolean accept) {
        Friendship friendship = friendshipRepository.findById(Objects.requireNonNull(friendshipId))
                .orElseThrow(() -> new RuntimeException("好友请求不存在"));

        if (!friendship.getAddressee().getUid().equals(userId)) {
            throw new RuntimeException("无权操作");
        }

        if (!"PENDING".equals(friendship.getStatus())) {
            throw new RuntimeException("请求状态不正确");
        }

        User me = friendship.getAddressee();
        String requesterId = friendship.getRequester().getUid();

        if (accept) {
            friendship.setStatus("ACCEPTED");
            sendAcceptNotification(me, requesterId);
        } else {
            friendship.setStatus("REJECTED");
            sendRejectNotification(me, requesterId);
        }
        friendshipRepository.save(friendship);
    }

    @Transactional(readOnly = true)
    public List<UserPublicProfileResponse> getFriends(String userId) {
        List<Friendship> friendships = friendshipRepository.findFriendsByUserId(userId);
        return friendships.stream().map(f -> {
            User friend = f.getRequester().getUid().equals(userId) ? f.getAddressee() : f.getRequester();
            return mapToPublicProfile(friend, userId);
        }).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public String getFriendshipStatus(String userId, String targetId) {
        Optional<Friendship> friendship = friendshipRepository.findFriendshipBetween(userId, targetId);
        if (friendship.isPresent()) {
            Friendship f = friendship.get();
            if ("PENDING".equals(f.getStatus())) {
                return f.getRequester().getUid().equals(userId) ? "SENT" : "PENDING";
            }
            return f.getStatus();
        }
        return "NONE";
    }

    @Transactional(readOnly = true)
    public List<FriendRequestResponse> getFriendRequests(String userId) {
        List<Friendship> requests = friendshipRepository.findByAddresseeUidAndStatus(userId, "PENDING");
        return requests.stream().map(f -> {
            FriendRequestResponse response = new FriendRequestResponse();
            response.setId(f.getId());
            response.setRequester(mapToPublicProfile(f.getRequester(), userId));
            response.setMessage(f.getMessage());
            response.setCreateTime(f.getCreateTime());
            response.setStatus(f.getStatus());
            return response;
        }).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<Friendship> getPendingRequests(String userId) {
        return friendshipRepository.findByAddresseeUidAndStatus(userId, "PENDING");
    }

    @Transactional(readOnly = true)
    public List<UserPublicProfileResponse> getRecommendedFriends(String userId) {
        User currentUser = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        UserProfile currentProfile = userProfileRepository.findByUserId(userId).orElse(currentUser.getProfile());
        UserPublicProfileResponse currentResponse = mapToPublicProfile(currentUser, userId);

        Set<String> acceptedFriendIds = friendshipRepository.findFriendsByUserId(userId).stream()
                .map(friendship -> friendship.getRequester().getUid().equals(userId)
                        ? friendship.getAddressee().getUid()
                        : friendship.getRequester().getUid())
                .collect(Collectors.toSet());

        return userRepository.findAll().stream()
                .filter(candidate -> candidate != null && candidate.isEnabled())
                .filter(candidate -> !Objects.equals(candidate.getUid(), userId))
                .filter(candidate -> !acceptedFriendIds.contains(candidate.getUid()))
                .filter(candidate -> candidate.getRoles() != null && candidate.getRoles().stream().anyMatch(role ->
                        "ROLE_STUDENT".equals(role.getRoleCode())
                                || "ROLE_TEACHER".equals(role.getRoleCode())
                                || "ROLE_EXPERT".equals(role.getRoleCode())))
                .map(candidate -> safeBuildRecommendedFriend(currentUser, currentProfile, currentResponse, candidate, userId))
                .filter(Objects::nonNull)
                .filter(candidate -> candidate.getMatchScore() != null && candidate.getMatchScore() > 0)
                .sorted(Comparator.comparing(UserPublicProfileResponse::getMatchScore).reversed())
                .limit(12)
                .collect(Collectors.toList());
    }

    private UserPublicProfileResponse safeBuildRecommendedFriend(
            User currentUser,
            UserProfile currentProfile,
            UserPublicProfileResponse currentResponse,
            User candidate,
            String currentUserId
    ) {
        try {
            return buildRecommendedFriend(currentUser, currentProfile, currentResponse, candidate, currentUserId);
        } catch (Exception e) {
            System.err.println("Skip recommended friend candidate " + (candidate != null ? candidate.getUid() : "unknown") + ": " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    private UserPublicProfileResponse buildRecommendedFriend(
            User currentUser,
            UserProfile currentProfile,
            UserPublicProfileResponse currentResponse,
            User candidate,
            String currentUserId
    ) {
        UserPublicProfileResponse response = mapToPublicProfile(candidate, currentUserId);

        double score = 0;
        List<String> reasons = new ArrayList<>();

        if (currentProfile != null && candidate.getProfile() != null) {
            if (currentProfile.getDepartment() != null
                    && candidate.getProfile().getDepartment() != null
                    && Objects.equals(currentProfile.getDepartment().getId(), candidate.getProfile().getDepartment().getId())) {
                score += 6;
                reasons.add("同院系协作沟通成本更低");
            } else if (currentProfile.getCollege() != null
                    && Objects.equals(currentProfile.getCollege(), candidate.getProfile().getCollege())) {
                score += 3;
                reasons.add("同学院背景更容易建立协作");
            }

            if (currentProfile.getMajor() != null
                    && candidate.getProfile().getMajor() != null
                    && Objects.equals(currentProfile.getMajor(), candidate.getProfile().getMajor())) {
                score += 2;
                reasons.add("专业方向接近");
            }
        }

        Set<String> currentCapabilities = extractCapabilityNames(currentResponse);
        Set<String> candidateCapabilities = extractCapabilityNames(response);
        Set<String> sharedCapabilities = new LinkedHashSet<>(currentCapabilities);
        sharedCapabilities.retainAll(candidateCapabilities);
        if (!sharedCapabilities.isEmpty()) {
            score += sharedCapabilities.size() * 2.5;
            reasons.add("共同能力标签: " + sharedCapabilities.stream().limit(2).collect(Collectors.joining("、")));
        }

        Set<String> currentDomains = extractReviewDomainNames(currentResponse);
        Set<String> candidateDomains = extractReviewDomainNames(response);
        Set<String> sharedDomains = new LinkedHashSet<>(currentDomains);
        sharedDomains.retainAll(candidateDomains);
        if (!sharedDomains.isEmpty()) {
            score += sharedDomains.size() * 2.0;
            reasons.add("关注相近竞赛领域: " + sharedDomains.stream().limit(2).collect(Collectors.joining("、")));
        }

        boolean currentIsStudent = hasRole(currentUser, "ROLE_STUDENT");
        boolean candidateIsMentor = hasRole(candidate, "ROLE_TEACHER") || hasRole(candidate, "ROLE_EXPERT");
        boolean currentIsMentor = hasRole(currentUser, "ROLE_TEACHER") || hasRole(currentUser, "ROLE_EXPERT");
        boolean candidateIsStudent = hasRole(candidate, "ROLE_STUDENT");
        if ((currentIsStudent && candidateIsMentor) || (currentIsMentor && candidateIsStudent)) {
            score += 2.5;
            reasons.add("角色互补，便于形成协作关系");
        }

        if (response.getLastLoginTime() != null) {
            score += 0.8;
            if (reasons.size() < 3) {
                reasons.add("近期活跃");
            }
        }

        if (reasons.isEmpty()) {
            return null;
        }

        response.setMatchScore(score);
        response.setMatchReason(reasons.stream().limit(3).collect(Collectors.joining("；")));
        return response;
    }

    private boolean hasRole(User user, String roleCode) {
        return user != null && user.getRoles().stream().anyMatch(role -> roleCode.equals(role.getRoleCode()));
    }

    private Set<String> extractCapabilityNames(UserPublicProfileResponse response) {
        Set<String> result = new HashSet<>();
        if (response == null) return result;
        if (response.getTagProfile() != null && response.getTagProfile().getSelectedCapabilities() != null) {
            response.getTagProfile().getSelectedCapabilities().stream()
                    .map(tag -> tag.getName())
                    .filter(Objects::nonNull)
                    .forEach(result::add);
        }
        if (response.getSkillTags() != null) {
            response.getSkillTags().stream().filter(Objects::nonNull).forEach(result::add);
        }
        return result;
    }

    private Set<String> extractReviewDomainNames(UserPublicProfileResponse response) {
        Set<String> result = new HashSet<>();
        if (response == null) return result;
        if (response.getTagProfile() != null && response.getTagProfile().getReviewDomains() != null) {
            response.getTagProfile().getReviewDomains().stream()
                    .map(tag -> tag.getName())
                    .filter(Objects::nonNull)
                    .forEach(result::add);
        }
        if (response.getExpertTags() != null) {
            response.getExpertTags().stream().filter(Objects::nonNull).forEach(result::add);
        }
        return result;
    }

    // Helper to map User to UserPublicProfileResponse
    @Transactional(readOnly = true)
    public UserPublicProfileResponse mapToPublicProfile(User user, String currentUserId) {
        try {
            UserPublicProfileResponse response = new UserPublicProfileResponse();
            response.setUid(user.getUid());
            response.setAvatar(user.getAvatar());
            response.setEmail(user.getEmail());
            
            if (user.getRoles() != null) {
                response.setRoles(user.getRoles().stream()
                        .map(r -> r.getRoleCode())
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toList()));
            } else {
                response.setRoles(new java.util.ArrayList<>());
            }
            
            Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(user.getUid());
            if (profileOpt.isPresent()) {
                UserProfile profile = profileOpt.get();
                response.setRealName(profile.getRealName());
                response.setNickname(UserNameUtils.resolveDisplayName(
                        profile.getRealName(),
                        user.getNickname(),
                        user.getUid(),
                        response.getRoles()));
                response.setIntroduction(profile.getIntroduction());
                response.setMajor(profile.getMajor());
                response.setTitle(profile.getTitle());
                response.setGrade(profile.getGrade());
                response.setCollege(profile.getCollege());
                response.setSkillTags(profile.getUserExpertTags() == null
                        ? new ArrayList<>()
                        : profile.getUserExpertTags().stream()
                                .filter(Objects::nonNull)
                                .map(ut -> ut.getExpertTag() != null ? ut.getExpertTag().getName() : null)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList()));
                
                if (profile.getUserExpertTags() != null) {
                    response.setExpertTags(profile.getUserExpertTags().stream()
                            .filter(java.util.Objects::nonNull)
                            .map(ut -> ut.getExpertTag() != null ? ut.getExpertTag().getName() : null)
                            .filter(java.util.Objects::nonNull)
                            .collect(Collectors.toList()));
                } else {
                    response.setExpertTags(new java.util.ArrayList<>());
                }
                
                response.setAwardsHistory(profile.getAwards() == null
                        ? new ArrayList<>()
                        : profile.getAwards().stream()
                                .filter(Objects::nonNull)
                                .map(com.example.subject_competition_management_system.entity.UserAward::getAwardName)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList()));

                recommendationService.populateSkillProfile(
                    user.getUid(),
                    profile,
                    response::setSkillLevels,
                    response::setSkillXP,
                    response::setEndorsements,
                    response::setVerifiedTags,
                    response::setRecommendedTags
                );
            }

            response.setTagProfile(unifiedTagService.getUserTagProfile(user.getUid()));
            if ((response.getSkillTags() == null || response.getSkillTags().isEmpty()) && response.getTagProfile() != null) {
                response.setSkillTags(Optional.ofNullable(response.getTagProfile().getSelectedCapabilities()).orElse(Collections.emptyList()).stream()
                        .map(com.example.subject_competition_management_system.dto.tag.TagLiteDto::getName)
                        .collect(Collectors.toList()));
            }
            if ((response.getRecommendedTags() == null || response.getRecommendedTags().isEmpty()) && response.getTagProfile() != null) {
                response.setRecommendedTags(Optional.ofNullable(response.getTagProfile().getRecommendedCapabilities()).orElse(Collections.emptyList()).stream()
                        .map(com.example.subject_competition_management_system.dto.tag.TagLiteDto::getName)
                        .collect(Collectors.toList()));
            }

            if (response.getNickname() == null) {
                response.setNickname(UserNameUtils.resolveDisplayName(null, user.getNickname(), user.getUid(), response.getRoles()));
            }

            if (currentUserId != null) {
                Optional<Friendship> friendship = friendshipRepository.findFriendshipBetween(currentUserId, user.getUid());
                if (friendship.isPresent()) {
                    Friendship f = friendship.get();
                    response.setFriendshipStatus(f.getStatus());
                    response.setFriend("ACCEPTED".equals(f.getStatus()));
                    // If I am requester and status is PENDING, then SENT
                    if ("PENDING".equals(f.getStatus()) && f.getRequester() != null && f.getRequester().getUid().equals(currentUserId)) {
                         response.setFriendshipStatus("SENT");
                    }
                } else {
                    response.setFriendshipStatus("NONE");
                    response.setFriend(false);
                }
            }
            
            response.setLastLoginTime(user.getLastLoginTime());
            
            return response;
        } catch (Exception e) {
            System.err.println("Error in mapToPublicProfile for user " + user.getUid() + ": " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }
}
