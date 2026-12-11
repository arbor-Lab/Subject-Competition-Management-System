package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class DomainWithCapabilitiesDto {
    private TagLiteDto domain;
    private List<TagLiteDto> capabilities = new ArrayList<>();

    public TagLiteDto getDomain() {
        return domain;
    }

    public void setDomain(TagLiteDto domain) {
        this.domain = domain;
    }

    public List<TagLiteDto> getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(List<TagLiteDto> capabilities) {
        this.capabilities = capabilities;
    }
}
