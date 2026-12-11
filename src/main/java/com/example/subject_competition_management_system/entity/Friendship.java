package com.example.subject_competition_management_system.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "friendships", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"requester_id", "addressee_id"})
})
public class Friendship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne
    @JoinColumn(name = "addressee_id", nullable = false)
    private User addressee;

    @Column(nullable = false)
    private String status; // PENDING, ACCEPTED, REJECTED

    @Column(name = "requester_top")
    private Boolean requesterTop = false;

    @Column(name = "addressee_top")
    private Boolean addresseeTop = false;

    @Column(name = "requester_muted")
    private Boolean requesterMuted = false;

    @Column(name = "addressee_muted")
    private Boolean addresseeMuted = false;

    @Column(name = "is_blocked")
    private boolean isBlocked = false;

    @Column(name = "message")
    private String message;

    @Column(name = "create_time")
    private LocalDateTime createTime = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getRequester() {
        return requester;
    }

    public void setRequester(User requester) {
        this.requester = requester;
    }

    public User getAddressee() {
        return addressee;
    }

    public void setAddressee(User addressee) {
        this.addressee = addressee;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isRequesterTop() {
        return Boolean.TRUE.equals(requesterTop);
    }

    public void setRequesterTop(boolean requesterTop) {
        this.requesterTop = requesterTop;
    }

    public boolean isAddresseeTop() {
        return Boolean.TRUE.equals(addresseeTop);
    }

    public void setAddresseeTop(boolean addresseeTop) {
        this.addresseeTop = addresseeTop;
    }

    public boolean isRequesterMuted() {
        return Boolean.TRUE.equals(requesterMuted);
    }

    public void setRequesterMuted(boolean requesterMuted) {
        this.requesterMuted = requesterMuted;
    }

    public boolean isAddresseeMuted() {
        return Boolean.TRUE.equals(addresseeMuted);
    }

    public void setAddresseeMuted(boolean addresseeMuted) {
        this.addresseeMuted = addresseeMuted;
    }

    public boolean isBlocked() {
        return isBlocked;
    }

    public void setBlocked(boolean blocked) {
        isBlocked = blocked;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
