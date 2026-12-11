package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class DomainCapabilitiesUpdateRequest {
    private List<Long> capabilityIds = new ArrayList<>();

    public List<Long> getCapabilityIds() {
        return capabilityIds;
    }

    public void setCapabilityIds(List<Long> capabilityIds) {
        this.capabilityIds = capabilityIds;
    }
}
