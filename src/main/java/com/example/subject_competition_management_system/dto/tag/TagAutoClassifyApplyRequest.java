package com.example.subject_competition_management_system.dto.tag;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class TagAutoClassifyApplyRequest {

    @NotBlank(message = "待归类文本不能为空")
    private String text;

    @NotNull(message = "上下文类型不能为空")
    private TagClassifyContextType contextType;

    private String targetId;

    private boolean confirmed;

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public TagClassifyContextType getContextType() {
        return contextType;
    }

    public void setContextType(TagClassifyContextType contextType) {
        this.contextType = contextType;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public void setConfirmed(boolean confirmed) {
        this.confirmed = confirmed;
    }
}
