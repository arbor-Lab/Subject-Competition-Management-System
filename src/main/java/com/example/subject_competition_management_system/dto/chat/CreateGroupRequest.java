package com.example.subject_competition_management_system.dto.chat;

import java.util.List;

public class CreateGroupRequest {
    private String name;
    private List<String> memberIds;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getMemberIds() {
        return memberIds;
    }

    public void setMemberIds(List<String> memberIds) {
        this.memberIds = memberIds;
    }
}
