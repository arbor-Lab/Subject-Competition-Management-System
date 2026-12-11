package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class ProfileTagsUpdateRequest {
    private List<Long> selectedCapabilityIds = new ArrayList<>();

    public List<Long> getSelectedCapabilityIds() {
        return selectedCapabilityIds;
    }

    public void setSelectedCapabilityIds(List<Long> selectedCapabilityIds) {
        this.selectedCapabilityIds = selectedCapabilityIds;
    }
}
