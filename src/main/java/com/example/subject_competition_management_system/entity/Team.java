package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "teams")
public class Team extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "competition_id", nullable = false)
    private Competition competition;

    @OneToMany(mappedBy = "team", fetch = FetchType.LAZY)
    private List<TeamMember> members = new ArrayList<>();

    @Transient
    private User captainOverride;

    private String slogan;

    public static final String STATUS_GATHERING = "GATHERING";
    public static final String STATUS_REGISTERED = "APPROVED"; // Spec says REGISTERED, current code uses APPROVED
    public static final String STATUS_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_COMPETING = "COMPETING";
    public static final String STATUS_ENDED = "ENDED";
    public static final String STATUS_DISBANDED = "DISBANDED";
    public static final String STATUS_NOT_REGISTERED = "NOT_REGISTERED";

    private String status; // GATHERING, APPROVED, COMPETING, ENDED, DISBANDED

    private String award; // e.g. "First Prize"

    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean isRecruiting = false;

    /**
     * 乐观锁版本号。入队/审批等改动队伍成员的操作必须让队伍聚合根参与写
     * （{@code LockModeType.OPTIMISTIC_FORCE_INCREMENT}），否则只插 team_members
     * 不会递增本字段，乐观锁形同虚设。
     */
    @Version
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private Long version = 0L;

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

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

    public Competition getCompetition() {
        return competition;
    }

    public void setCompetition(Competition competition) {
        this.competition = competition;
    }

    public List<TeamMember> getMembers() {
        return members;
    }

    public void setMembers(List<TeamMember> members) {
        this.members = members;
    }

    public User getCaptain() {
        if (captainOverride != null) {
            return captainOverride;
        }
        if (members == null) {
            return null;
        }
        return members.stream()
                .filter(member -> member != null && "CAPTAIN".equals(member.getRole()))
                .map(TeamMember::getUser)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    public void setCaptain(User captain) {
        this.captainOverride = captain;
    }

    public String getSlogan() {
        return slogan;
    }

    public void setSlogan(String slogan) {
        this.slogan = slogan;
    }

    public String getAward() {
        return award;
    }

    public void setAward(String award) {
        this.award = award;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Boolean getIsRecruiting() {
        return isRecruiting;
    }

    public void setIsRecruiting(Boolean isRecruiting) {
        this.isRecruiting = isRecruiting;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Team team = (Team) o;
        return Objects.equals(id, team.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
