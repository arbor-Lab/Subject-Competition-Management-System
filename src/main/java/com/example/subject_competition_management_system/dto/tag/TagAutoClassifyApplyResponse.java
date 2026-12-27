package com.example.subject_competition_management_system.dto.tag;

public class TagAutoClassifyApplyResponse extends TagAutoClassifyResponse {

    private boolean applied;
    private String source;
    private String targetId;

    public static TagAutoClassifyApplyResponse from(TagAutoClassifyResponse base, boolean applied, String source, String targetId) {
        TagAutoClassifyApplyResponse response = new TagAutoClassifyApplyResponse();
        response.setDomainCode(base.getDomainCode());
        response.setCapabilityCodes(base.getCapabilityCodes());
        response.setConfidence(base.getConfidence());
        response.setReason(base.getReason());
        response.setDecision(base.getDecision());
        response.setDegraded(base.isDegraded());
        response.setApplied(applied);
        response.setSource(source);
        response.setTargetId(targetId);
        return response;
    }

    public boolean isApplied() {
        return applied;
    }

    public void setApplied(boolean applied) {
        this.applied = applied;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }
}
