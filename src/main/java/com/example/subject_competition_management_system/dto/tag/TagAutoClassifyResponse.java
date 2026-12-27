package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class TagAutoClassifyResponse {

    private String domainCode;
    private List<String> capabilityCodes = new ArrayList<>();
    private double confidence;
    private String reason;
    private TagClassifyDecision decision = TagClassifyDecision.IGNORED;
    private boolean degraded;

    public static TagAutoClassifyResponse emptyDegraded() {
        TagAutoClassifyResponse response = new TagAutoClassifyResponse();
        response.setDomainCode(null);
        response.setCapabilityCodes(new ArrayList<>());
        response.setConfidence(0.0);
        response.setReason("");
        response.setDecision(TagClassifyDecision.IGNORED);
        response.setDegraded(true);
        return response;
    }

    public String getDomainCode() {
        return domainCode;
    }

    public void setDomainCode(String domainCode) {
        this.domainCode = domainCode;
    }

    public List<String> getCapabilityCodes() {
        return capabilityCodes;
    }

    public void setCapabilityCodes(List<String> capabilityCodes) {
        this.capabilityCodes = capabilityCodes != null ? new ArrayList<>(capabilityCodes) : new ArrayList<>();
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public TagClassifyDecision getDecision() {
        return decision;
    }

    public void setDecision(TagClassifyDecision decision) {
        this.decision = decision;
    }

    public boolean isDegraded() {
        return degraded;
    }

    public void setDegraded(boolean degraded) {
        this.degraded = degraded;
    }
}
