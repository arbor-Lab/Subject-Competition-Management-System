package com.example.subject_competition_management_system;

import com.example.subject_competition_management_system.dto.request.LoginRequest;
import com.example.subject_competition_management_system.dto.user.UpdateProfileRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void updateProfilePersistsAwardsHistoryWithoutTransientObjectException() throws Exception {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUid("2024013001");
        loginRequest.setPassword("123456");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Objects.requireNonNull(objectMapper.writeValueAsString(loginRequest))))
                .andExpect(status().isOk())
                .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token")
                .asText();

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setIntroduction("集成测试个人简介");
        request.setAwardsHistory(List.of("2026 校赛一等奖", "2025 省赛二等奖"));

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Objects.requireNonNull(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.introduction").value("集成测试个人简介"))
                .andExpect(jsonPath("$.awardsHistory[0]").value("2026 校赛一等奖"))
                .andExpect(jsonPath("$.awardsHistory[1]").value("2025 省赛二等奖"));
    }

    @Test
    void updateProfilePersistsSkillTagsFromSaveAction() throws Exception {
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUid("2024013001");
        loginRequest.setPassword("123456");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Objects.requireNonNull(objectMapper.writeValueAsString(loginRequest))))
                .andExpect(status().isOk())
                .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token")
                .asText();

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setSkillTags(List.of("Spring Boot", "个人中心测试技能"));

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Objects.requireNonNull(objectMapper.writeValueAsString(request))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skillTags", Matchers.hasSize(2)))
                .andExpect(jsonPath("$.skillTags", Matchers.hasItems("Spring Boot", "个人中心测试技能")));
    }
}
