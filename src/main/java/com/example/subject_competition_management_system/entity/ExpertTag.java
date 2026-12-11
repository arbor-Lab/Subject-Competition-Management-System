package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "sys_expert_tags")
public class ExpertTag extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(name = "group_name", length = 50)
    private String groupName;

    private String description;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "expert_tag_relations",
            joinColumns = @JoinColumn(name = "tag_id"),
            inverseJoinColumns = @JoinColumn(name = "related_tag_id")
    )
    private java.util.List<ExpertTag> relatedTags = new java.util.ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public java.util.List<ExpertTag> getRelatedTags() {
        return relatedTags;
    }

    public void setRelatedTags(java.util.List<ExpertTag> relatedTags) {
        this.relatedTags = relatedTags;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ExpertTag expertTag = (ExpertTag) o;
        return Objects.equals(id, expertTag.id) && Objects.equals(name, expertTag.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name);
    }
}
