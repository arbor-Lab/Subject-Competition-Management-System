package com.example.subject_competition_management_system;

import com.example.subject_competition_management_system.dto.competition.CompetitionRequest;
import com.example.subject_competition_management_system.dto.request.LoginRequest;
import com.example.subject_competition_management_system.dto.request.SignupRequest;
import com.example.subject_competition_management_system.dto.team.TeamCreateRequest;
import com.example.subject_competition_management_system.dto.work.WorkGradeRequest;
import com.example.subject_competition_management_system.dto.work.WorkSubmitRequest;
import com.example.subject_competition_management_system.service.CompetitionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class FullFlowIntegrationTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @Autowired
        private CompetitionService competitionService;

        @Test
        public void testFullFlow() throws Exception {
                // Generate unique 10-digit usernames to follow the new rules (First 4 digits =
                // Year)
                String currentYear = "2025";
                String teacherName = currentYear
                                + UUID.randomUUID().toString().replaceAll("[^0-9]", "").substring(0, 6);
                String studentName = currentYear
                                + UUID.randomUUID().toString().replaceAll("[^0-9]", "").substring(0, 6);

                // 1. Register Teacher
                SignupRequest teacherSignup = new SignupRequest();
                teacherSignup.setUid(teacherName);
                teacherSignup.setEmail(teacherName + "@example.com");
                teacherSignup.setPassword("123456");
                Set<String> teacherRoles = new HashSet<>();
                teacherRoles.add("teacher");
                teacherSignup.setRole(teacherRoles);

                mockMvc.perform(post("/api/auth/signup")
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(teacherSignup))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.message").value("用户注册成功!"));

                // 2. Register Student
                SignupRequest studentSignup = new SignupRequest();
                studentSignup.setUid(studentName);
                studentSignup.setEmail(studentName + "@example.com");
                studentSignup.setPassword("123456");
                Set<String> studentRoles = new HashSet<>();
                studentRoles.add("user");
                studentSignup.setRole(studentRoles);

                mockMvc.perform(post("/api/auth/signup")
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(studentSignup))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.message").value("用户注册成功!"));

                // 3. Login Teacher
                LoginRequest teacherLogin = new LoginRequest();
                teacherLogin.setUid(teacherName);
                teacherLogin.setPassword("123456");

                MvcResult teacherLoginResult = mockMvc.perform(post("/api/auth/signin")
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(teacherLogin))))
                                .andExpect(status().isOk())
                                .andReturn();

                String teacherToken = objectMapper.readTree(teacherLoginResult.getResponse().getContentAsString())
                                .get("token").asText();

                // 4. Login Student
                LoginRequest studentLogin = new LoginRequest();
                studentLogin.setUid(studentName);
                studentLogin.setPassword("123456");

                MvcResult studentLoginResult = mockMvc.perform(post("/api/auth/signin")
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(studentLogin))))
                                .andExpect(status().isOk())
                                .andReturn();

                String studentToken = objectMapper.readTree(studentLoginResult.getResponse().getContentAsString())
                                .get("token").asText();

                // 5. Create Competition (Teacher)
                CompetitionRequest compRequest = new CompetitionRequest();
                compRequest.setTitle("Test Competition " + UUID.randomUUID());
                compRequest.setDescription("Description");
                compRequest.setRules("Rules");
                compRequest.setType("Type");
                compRequest.setLevel("Level");
                compRequest.setHostUnit("Host");
                compRequest.setCoverUrl("http://example.com/cover.jpg");

                java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME;
                compRequest.setRegStartTime(java.time.LocalDateTime.now().minusDays(1).format(formatter));
                compRequest.setRegEndTime(java.time.LocalDateTime.now().plusDays(1).format(formatter));
                compRequest.setCompStartTime(java.time.LocalDateTime.now().minusMinutes(1).format(formatter));
                compRequest.setCompEndTime(java.time.LocalDateTime.now().plusDays(3).format(formatter));
                compRequest.setReviewStartTime(java.time.LocalDateTime.now().plusDays(4).format(formatter));
                compRequest.setReviewEndTime(java.time.LocalDateTime.now().plusDays(5).format(formatter));
                compRequest.setConclusionTime(java.time.LocalDateTime.now().plusDays(6).format(formatter));

                compRequest.setMinTeamMembers(1);
                compRequest.setMaxParticipants(5);

                compRequest.setTags(java.util.Arrays.asList("Tag1", "Tag2"));

                java.util.Map<String, Object> scoreParam = new java.util.HashMap<>();
                scoreParam.put("name", "Innovation");
                scoreParam.put("weight", 100);
                compRequest.setScoringParams(java.util.Collections.singletonList(scoreParam));

                java.util.Map<String, Object> awardParam = new java.util.HashMap<>();
                awardParam.put("name", "First Prize");
                awardParam.put("count", 1);
                awardParam.put("priority", 1);
                compRequest.setAwardParams(java.util.Collections.singletonList(awardParam));

                MvcResult compResult = mockMvc.perform(post("/api/competitions")
                                .header("Authorization", "Bearer " + teacherToken)
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(compRequest))))
                                .andExpect(status().isOk())
                                .andReturn();

                Long competitionId = objectMapper.readTree(compResult.getResponse().getContentAsString())
                                .get("id").asLong();

                // 6. Create Team (Student)
                TeamCreateRequest teamRequest = new TeamCreateRequest();
                teamRequest.setCompetitionId(competitionId);
                teamRequest.setName("Test Team " + UUID.randomUUID());
                teamRequest.setSlogan("We win");

                MvcResult teamResult = mockMvc.perform(post("/api/teams")
                                .header("Authorization", "Bearer " + studentToken)
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(teamRequest))))
                                .andExpect(status().isOk())
                                .andReturn();

                Long teamId = objectMapper.readTree(teamResult.getResponse().getContentAsString())
                                .get("id").asLong();

                // 6.5 推进竞赛状态：新建竞赛默认 PUBLISHED，按时间规则刷新到报名/进行中阶段，
                //     否则提交作品会被阶段校验拦截
                competitionService.updateCompetitionStatuses();

                // 7. Submit Work (Student)
                WorkSubmitRequest workRequest = new WorkSubmitRequest();
                workRequest.setTeamId(teamId);
                workRequest.setTitle("My Work");
                workRequest.setDescription("Work Description");
                workRequest.setFileUrl("http://example.com/work.zip");

                MvcResult workResult = mockMvc.perform(post("/api/works")
                                .header("Authorization", "Bearer " + studentToken)
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(workRequest))))
                                .andExpect(status().isOk())
                                .andReturn();

                Long workId = objectMapper.readTree(workResult.getResponse().getContentAsString())
                                .get("id").asLong();

                // 8. Grade Work (Teacher)
                WorkGradeRequest gradeRequest = new WorkGradeRequest();
                gradeRequest.setScore(90.0);
                gradeRequest.setFeedback("Good job");

                mockMvc.perform(post("/api/works/" + workId + "/grade")
                                .header("Authorization", "Bearer " + teacherToken)
                                .contentType(Objects.requireNonNull(MediaType.APPLICATION_JSON))
                                .content(Objects.requireNonNull(objectMapper.writeValueAsString(gradeRequest))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.score").value(90.0))
                                .andExpect(jsonPath("$.feedback").value("Good job"))
                                .andExpect(jsonPath("$.status").value("GRADED"));
        }
}
