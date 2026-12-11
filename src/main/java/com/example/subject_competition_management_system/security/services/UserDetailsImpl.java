package com.example.subject_competition_management_system.security.services;

import com.example.subject_competition_management_system.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class UserDetailsImpl implements UserDetails {
    private static final long serialVersionUID = 1L;

    private String uid;
    private String email;
    private String nickname;
    private String avatar;
    private Long departmentId;
    private boolean enabled;

    @JsonIgnore
    private String password;

    private Collection<? extends GrantedAuthority> authorities;

    public UserDetailsImpl(String uid, String email, String nickname, String avatar, String password,
                           Long departmentId, boolean enabled, Collection<? extends GrantedAuthority> authorities) {
        this.uid = uid;
        this.email = email;
        this.nickname = nickname;
        this.avatar = avatar;
        this.password = password;
        this.departmentId = departmentId;
        this.enabled = enabled;
        this.authorities = authorities;
    }

    public static UserDetailsImpl build(User user) {
        List<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> new SimpleGrantedAuthority(role.getRoleCode()))
                .collect(Collectors.toList());

        Long deptId = (user.getProfile() != null && user.getProfile().getDepartment() != null) 
                ? user.getProfile().getDepartment().getId() : null;

        return new UserDetailsImpl(
                user.getUid(),
                user.getEmail(),
                user.getNickname(),
                user.getAvatar(),
                user.getPassword(),
                deptId,
                user.isEnabled(),
                authorities);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    public String getUid() {
        return uid;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public String getEmail() {
        return email;
    }

    public String getNickname() {
        return nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return uid;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        UserDetailsImpl user = (UserDetailsImpl) o;
        return Objects.equals(uid, user.uid);
    }
}
