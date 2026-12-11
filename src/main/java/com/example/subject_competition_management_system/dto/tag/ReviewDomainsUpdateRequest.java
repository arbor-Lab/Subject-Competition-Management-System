package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class ReviewDomainsUpdateRequest {
    private List<Long> reviewDomainIds = new ArrayList<>();

    public List<Long> getReviewDomainIds() {
        return reviewDomainIds;
    }

    public void setReviewDomainIds(List<Long> reviewDomainIds) {
        this.reviewDomainIds = reviewDomainIds;
    }
}
