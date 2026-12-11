package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "peer_endorsements")
public class PeerEndorsement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "endorser_id", nullable = false)
    private User endorser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tag_id", nullable = false)
    private ExpertTag expertTag;

    @Transient
    private String skillTagOverride;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "competition_id")
    private Competition competition; // Optional: associated competition context

    private String comment;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getEndorser() {
        return endorser;
    }

    public void setEndorser(User endorser) {
        this.endorser = endorser;
    }

    public User getRecipient() {
        return recipient;
    }

    public void setRecipient(User recipient) {
        this.recipient = recipient;
    }

    public String getSkillTag() {
        if (skillTagOverride != null) {
            return skillTagOverride;
        }
        return expertTag != null ? expertTag.getName() : null;
    }

    public void setSkillTag(String skillTag) {
        this.skillTagOverride = skillTag;
    }

    public ExpertTag getExpertTag() {
        return expertTag;
    }

    public void setExpertTag(ExpertTag expertTag) {
        this.expertTag = expertTag;
        this.skillTagOverride = expertTag != null ? expertTag.getName() : null;
    }

    public Competition getCompetition() {
        return competition;
    }

    public void setCompetition(Competition competition) {
        this.competition = competition;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
