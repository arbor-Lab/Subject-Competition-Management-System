package com.example.subject_competition_management_system.dto.team;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class TeamUpdateRequest {
    @NotBlank
    @Size(min = 3, max = 50)
    private String name;

    @Size(max = 100)
    private String slogan;

    private Boolean isRecruiting;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSlogan() {
        return slogan;
    }

    public void setSlogan(String slogan) {
        this.slogan = slogan;
    }

    public Boolean getIsRecruiting() {
        return isRecruiting;
    }

    public void setIsRecruiting(Boolean isRecruiting) {
        this.isRecruiting = isRecruiting;
    }
}
