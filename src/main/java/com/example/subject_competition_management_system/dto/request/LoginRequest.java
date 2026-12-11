package com.example.subject_competition_management_system.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class LoginRequest {
    @NotBlank(message = "UID不能为空")
    @Pattern(regexp = "^[0-9]{10}$", message = "用户UID必须为10位数字ID")
    private String uid;

    @NotBlank(message = "密码不能为空")
    private String password;

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
