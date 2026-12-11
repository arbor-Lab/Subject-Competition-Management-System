package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "sys_tags")
public class Tag extends BaseEntity {

    public static final String TYPE_DOMAIN = "DOMAIN";
    public static final String TYPE_CAPABILITY = "CAPABILITY";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 128)
    private String code;

    @Column(name = "name_zh", nullable = false, length = 255)
    private String nameZh;

    @Column(name = "name_en", length = 255)
    private String nameEn;

    @Column(name = "tag_type", nullable = false, length = 32)
    private String tagType;

    @Column(length = 32, nullable = false)
    private String status = STATUS_ACTIVE;

    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    @Column(length = 500)
    private String description;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "tag_domain_capabilities",
            joinColumns = @JoinColumn(name = "domain_id"),
            inverseJoinColumns = @JoinColumn(name = "capability_id")
    )
    private Set<Tag> capabilityTags = new LinkedHashSet<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getNameZh() {
        return nameZh;
    }

    public void setNameZh(String nameZh) {
        this.nameZh = nameZh;
    }

    public String getNameEn() {
        return nameEn;
    }

    public void setNameEn(String nameEn) {
        this.nameEn = nameEn;
    }

    public String getTagType() {
        return tagType;
    }

    public void setTagType(String tagType) {
        this.tagType = tagType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Set<Tag> getCapabilityTags() {
        return capabilityTags;
    }

    public void setCapabilityTags(Set<Tag> capabilityTags) {
        this.capabilityTags = capabilityTags;
    }

    public String getDisplayName() {
        return nameZh != null && !nameZh.isBlank() ? nameZh : nameEn;
    }

    public String getName() {
        return getDisplayName();
    }

    public void setName(String name) {
        this.nameZh = name;
    }

    public String getGroupName() {
        return TYPE_DOMAIN.equals(tagType) ? "领域" : "技能";
    }

    public void setGroupName(String groupName) {
        if ("领域".equals(groupName)) {
            this.tagType = TYPE_DOMAIN;
        } else if ("技能".equals(groupName)) {
            this.tagType = TYPE_CAPABILITY;
        }
    }

    public Set<Tag> getRelatedTags() {
        return capabilityTags;
    }

    public void setRelatedTags(Set<Tag> relatedTags) {
        this.capabilityTags = relatedTags;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Tag tag = (Tag) o;
        return Objects.equals(id, tag.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
