package com.example.subject_competition_management_system.performance;

import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Role;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.TeamApplication;
import com.example.subject_competition_management_system.entity.TeamMember;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.RoleRepository;
import com.example.subject_competition_management_system.repository.TeamApplicationRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.service.TeamService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 50 线程并发抢最后一个空位。
 *
 * <p>队伍上限 3 人、已有 2 人，50 个不同的待审申请同时被队长通过。期望结果：
 * 恰好 1 个成功、49 个被"满员"或"乐观锁冲突"拦下，最终成员数严格等于 3。</p>
 */
@SpringBootTest
class TeamConcurrencyTest {

    private static final int THREADS = 50;
    private static final int MAX_SIZE = 3;
    private static final String PREFIX = "K";

    @Autowired
    private TeamService teamService;
    @Autowired
    private TeamRepository teamRepository;
    @Autowired
    private TeamMemberRepository teamMemberRepository;
    @Autowired
    private TeamApplicationRepository teamApplicationRepository;
    @Autowired
    private CompetitionRepository competitionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void concurrentApprovalForLastSlotNeverExceedsCapacity() throws Exception {
        Long teamId;
        List<Long> applicationIds = new ArrayList<>();
        String captainUid;

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Object[] fixture = tx.execute(status -> {
            Role student = roleRepository.findAll().stream()
                    .filter(r -> "ROLE_STUDENT".equals(r.getRoleCode()))
                    .findFirst()
                    .orElseThrow();

            Competition competition = new Competition();
            competition.setTitle("并发抢位竞赛");
            competition.setCoverUrl("/cover.png");
            competition.setType("TEAM");
            competition.setLevel("school");
            competition.setHostUnit("测试学院");
            competition.setDescription("简介");
            competition.setRules("规则");
            competition.setStatus(Competition.STATUS_PUBLISHED);
            competition.setCreatedBy("K000000001");
            competition.setMaxParticipants(MAX_SIZE);
            LocalDateTime now = LocalDateTime.now();
            competition.setRegStartTime(now.minusDays(1));
            competition.setRegEndTime(now.plusDays(10));
            competition.setCompStartTime(now.plusDays(11));
            competition.setCompEndTime(now.plusDays(20));
            competition.setReviewStartTime(now.plusDays(21));
            competition.setReviewEndTime(now.plusDays(30));
            competition.setConclusionTime(now.plusDays(31));
            competition = competitionRepository.save(competition);

            Team team = new Team();
            team.setName("只剩一个空位队");
            team.setCompetition(competition);
            team.setStatus(Team.STATUS_GATHERING);
            team.setIsRecruiting(true);
            team = teamRepository.save(team);

            User captain = persistUser(PREFIX + "CAP000001", "队长", student);
            TeamMember captainMember = new TeamMember();
            captainMember.setTeam(team);
            captainMember.setUser(captain);
            captainMember.setRole("CAPTAIN");
            teamMemberRepository.save(captainMember);

            User second = persistUser(PREFIX + "MEM000001", "老队员", student);
            TeamMember secondMember = new TeamMember();
            secondMember.setTeam(team);
            secondMember.setUser(second);
            secondMember.setRole("MEMBER");
            teamMemberRepository.save(secondMember);

            List<Long> ids = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                User applicant = persistUser(String.format("%sAPP%06d", PREFIX, i), "抢位者" + i, student);
                TeamApplication application = new TeamApplication();
                application.setTeam(team);
                application.setUser(applicant);
                application.setMessage("申请入队");
                application.setStatus("PENDING");
                ids.add(teamApplicationRepository.save(application).getId());
            }
            entityManager.flush();
            entityManager.clear();
            return new Object[]{team.getId(), ids, captain.getUid()};
        });

        teamId = (Long) fixture[0];
        @SuppressWarnings("unchecked")
        List<Long> ids = (List<Long>) fixture[1];
        applicationIds.addAll(ids);
        captainUid = (String) fixture[2];

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);

        AtomicInteger success = new AtomicInteger();
        AtomicInteger capacityRejected = new AtomicInteger();
        AtomicInteger optimisticConflict = new AtomicInteger();
        AtomicInteger otherFailure = new AtomicInteger();

        for (Long applicationId : applicationIds) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    teamService.handleApplication(applicationId, captainUid, true);
                    success.incrementAndGet();
                } catch (OptimisticLockingFailureException e) {
                    optimisticConflict.incrementAndGet();
                } catch (Exception e) {
                    String message = e.getMessage() == null ? "" : e.getMessage();
                    if (message.contains("上限") || message.contains("满")) {
                        capacityRejected.incrementAndGet();
                    } else {
                        otherFailure.incrementAndGet();
                        System.out.println("[CONCURRENCY][other] " + e.getClass().getName() + ": " + message);
                    }
                } finally {
                    done.countDown();
                }
            });
        }

        assertTrue(ready.await(30, TimeUnit.SECONDS), "线程未全部就绪");
        start.countDown();
        assertTrue(done.await(120, TimeUnit.SECONDS), "并发任务未在 120s 内结束");
        pool.shutdown();

        long finalMembers = teamMemberRepository.countByTeamIdAndRoleNot(teamId, "ADVISOR");
        long version = teamRepository.findById(teamId).orElseThrow().getVersion();

        System.out.printf("[CONCURRENCY][approve] threads=%d success=%d capacity_rejected=%d "
                        + "optimistic_conflict=%d other_failure=%d final_members=%d team_version=%d%n",
                THREADS, success.get(), capacityRejected.get(), optimisticConflict.get(),
                otherFailure.get(), finalMembers, version);

        assertEquals(1, success.get(), "仅允许 1 名学生抢占最后 1 个空位");
        assertEquals(MAX_SIZE, finalMembers, "最终队伍人数必须严格等于上限，绝不超员");
        assertEquals(THREADS - 1, capacityRejected.get() + optimisticConflict.get(),
                "其余 49 个请求必须被满员校验或乐观锁拦下");
        assertEquals(0, otherFailure.get(), "不应出现与并发控制无关的异常");
        assertTrue(version >= 1, "队伍版本号必须被递增，否则乐观锁没有真正参与写");
    }

    private User persistUser(String uid, String nickname, Role role) {
        User user = new User();
        user.setUid(uid);
        user.setPassword("x");
        user.setEmail(uid.toLowerCase() + "@test.local");
        user.setNickname(nickname);
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        return userRepository.save(user);
    }
}
