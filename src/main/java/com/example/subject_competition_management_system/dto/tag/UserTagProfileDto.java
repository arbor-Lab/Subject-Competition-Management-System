package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class UserTagProfileDto {
    private List<TagLiteDto> selectedCapabilities = new ArrayList<>();
    private List<TagLiteDto> recommendedCapabilities = new ArrayList<>();
    private List<Long> verifiedCapabilityIds = new ArrayList<>();
    private List<UserTagFactDto> facts = new ArrayList<>();
    private List<TagLiteDto> reviewDomains = new ArrayList<>();

    public List<TagLiteDto> getSelectedCapabilities() {
        return selectedCapabilities;
    }

    public void setSelectedCapabilities(List<TagLiteDto> selectedCapabilities) {
        this.selectedCapabilities = selectedCapabilities;
    }

    public List<TagLiteDto> getRecommendedCapabilities() {
        return recommendedCapabilities;
    }

    public void setRecommendedCapabilities(List<TagLiteDto> recommendedCapabilities) {
        this.recommendedCapabilities = recommendedCapabilities;
    }

    public List<Long> getVerifiedCapabilityIds() {
        return verifiedCapabilityIds;
    }

    public void setVerifiedCapabilityIds(List<Long> verifiedCapabilityIds) {
        this.verifiedCapabilityIds = verifiedCapabilityIds;
    }

    public List<UserTagFactDto> getFacts() {
        return facts;
    }

    public void setFacts(List<UserTagFactDto> facts) {
        this.facts = facts;
    }

    public List<TagLiteDto> getReviewDomains() {
        return reviewDomains;
    }

    public void setReviewDomains(List<TagLiteDto> reviewDomains) {
        this.reviewDomains = reviewDomains;
    }
}
