package com.example.subject_competition_management_system.dto.tag;

import java.util.ArrayList;
import java.util.List;

public class TagBootstrapResponse {
    private List<TagLiteDto> domains = new ArrayList<>();
    private List<TagLiteDto> capabilities = new ArrayList<>();
    private List<DomainWithCapabilitiesDto> domainMappings = new ArrayList<>();

    public List<TagLiteDto> getDomains() {
        return domains;
    }

    public void setDomains(List<TagLiteDto> domains) {
        this.domains = domains;
    }

    public List<TagLiteDto> getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(List<TagLiteDto> capabilities) {
        this.capabilities = capabilities;
    }

    public List<DomainWithCapabilitiesDto> getDomainMappings() {
        return domainMappings;
    }

    public void setDomainMappings(List<DomainWithCapabilitiesDto> domainMappings) {
        this.domainMappings = domainMappings;
    }
}
