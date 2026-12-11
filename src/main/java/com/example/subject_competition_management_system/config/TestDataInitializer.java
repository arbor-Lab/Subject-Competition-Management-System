package com.example.subject_competition_management_system.config;

import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@org.springframework.core.annotation.Order(2)
@ConditionalOnProperty(prefix = "app.seed", name = "startup-enabled", havingValue = "true")
public class TestDataInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private PeerEndorsementRepository peerEndorsementRepository;

    @Autowired
    private AppealRepository appealRepository;

    @Autowired
    private CompetitionConfigRepository competitionConfigRepository;

    @Autowired
    private CompetitionReservationRepository competitionReservationRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private WorkVersionRepository workVersionRepository;

    @Autowired
    private ReviewTemplateRepository reviewTemplateRepository;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ChatGroupMemberRepository chatGroupMemberRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        System.out.println(">>> [TestDataInitializer] Initializing test data for empty tables...");

        List<User> users = userRepository.findAll();
        List<Competition> competitions = competitionRepository.findAll();
        List<Work> works = workRepository.findAll();

        if (users.isEmpty() || competitions.isEmpty() || works.isEmpty()) {
            System.out.println(">>> [TestDataInitializer] Skipping data initialization as basic entities (User, Competition, Work) are missing.");
            return;
        }

        User student1 = users.stream().filter(u -> u.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_STUDENT"))).findFirst().orElse(users.get(0));
        User student2 = users.stream().filter(u -> u.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_STUDENT"))).skip(1).findFirst().orElse(users.size() > 1 ? users.get(1) : users.get(0));
        User teacher = users.stream().filter(u -> u.getRoles().stream().anyMatch(r -> r.getRoleCode().equals("ROLE_TEACHER"))).findFirst().orElse(users.get(0));
        Competition comp1 = competitions.get(0);
        Work work1 = works.get(0);

        // 1. Peer Endorsements
        if (peerEndorsementRepository.count() == 0) {
            PeerEndorsement pe = new PeerEndorsement();
            pe.setEndorser(student2);
            pe.setRecipient(student1);
            pe.setSkillTag("Java");
            pe.setComment("团队中 Java 开发能力极强，代码风格规范。");
            pe.setCompetition(comp1);
            peerEndorsementRepository.save(pe);
            System.out.println(">>> [TestDataInitializer] Created test PeerEndorsement.");
        }

        // 2. Appeals
        if (appealRepository.count() == 0) {
            Appeal appeal = new Appeal();
            appeal.setWork(work1);
            appeal.setStudent(student1);
            appeal.setReason("认为评分偏差较大，希望重新核实创新性得分。");
            appeal.setStatus("PENDING");
            appeal.setCreateTime(LocalDateTime.now());
            appealRepository.save(appeal);
            System.out.println(">>> [TestDataInitializer] Created test Appeal.");
        }

        // 3. Competition Configs
        if (competitionConfigRepository.count() == 0) {
            CompetitionConfig config = new CompetitionConfig();
            config.setCompetition(comp1);
            config.setConfigKey("ALLOW_EXTERNAL_FILES");
            config.setConfigValue("{\"enabled\": true, \"max_size_mb\": 50}");
            competitionConfigRepository.save(config);
            System.out.println(">>> [TestDataInitializer] Created test CompetitionConfig.");
        }

        // 4. Competition Reservations
        if (competitionReservationRepository.count() == 0) {
            CompetitionReservation res = new CompetitionReservation();
            res.setUser(student1);
            res.setCompetition(comp1);
            res.setCreateTime(LocalDateTime.now());
            competitionReservationRepository.save(res);
            System.out.println(">>> [TestDataInitializer] Created test CompetitionReservation.");
        }

        // 5. Audit Logs
        if (auditLogRepository.count() == 0) {
            AuditLog log = new AuditLog();
            log.setOperation("LOGIN");
            log.setOperatorId(student1.getUid());
            log.setTarget("AUTH_SYSTEM");
            log.setDetails("User logged in successfully.");
            log.setIpAddress("127.0.0.1");
            log.setCreateTime(LocalDateTime.now());
            auditLogRepository.save(log);
            System.out.println(">>> [TestDataInitializer] Created test AuditLog.");
        }

        // 6. Work Versions
        if (workVersionRepository.count() == 0) {
            WorkVersion v1 = new WorkVersion();
            v1.setWork(work1);
            v1.setVersionNumber(1);
            v1.setFileUrl("/files/v1/submission.zip");
            v1.setRemark("Initial submission");
            v1.setIsFinal(true);
            v1.setSubmitTime(LocalDateTime.now().minusDays(1));
            workVersionRepository.save(v1);
            System.out.println(">>> [TestDataInitializer] Created test WorkVersion.");
        }

        // 7. Review Templates
        if (reviewTemplateRepository.count() == 0) {
            ReviewTemplate template = new ReviewTemplate();
            template.setCompetition(comp1);
            template.setTitle("标准学科竞赛评审模板");
            reviewTemplateRepository.save(template);

            String[] names = {"创新性", "完整性", "实用性"};
            double[] weights = {40.0, 30.0, 30.0};
            for (int i = 0; i < names.length; i++) {
                ReviewTemplateCriteria criteria = new ReviewTemplateCriteria();
                criteria.setTemplate(template);
                criteria.setName(names[i]);
                criteria.setWeight(weights[i]);
                template.getCriteria().add(criteria);
            }
            reviewTemplateRepository.save(template);
            System.out.println(">>> [TestDataInitializer] Created test ReviewTemplate.");
        }

        // 8. Chat Groups and Messages
        if (chatGroupRepository.count() == 0) {
            ChatGroup group = new ChatGroup();
            group.setName("竞赛交流群 - " + comp1.getTitle());
            group.setCreator(teacher);
            group.setCreateTime(LocalDateTime.now());
            chatGroupRepository.save(group);

            ChatGroupMember m1 = new ChatGroupMember();
            m1.setGroup(group);
            m1.setUser(teacher);
            m1.setRole("OWNER");
            m1.setJoinTime(LocalDateTime.now());
            chatGroupMemberRepository.save(m1);

            if (!student1.getUid().equals(teacher.getUid())) {
                ChatGroupMember m2 = new ChatGroupMember();
                m2.setGroup(group);
                m2.setUser(student1);
                m2.setRole("MEMBER");
                m2.setJoinTime(LocalDateTime.now());
                chatGroupMemberRepository.save(m2);
            }

            ChatMessage msg = new ChatMessage();
            msg.setSender(teacher);
            msg.setGroup(group);
            msg.setContent("欢迎大家参加本次竞赛，有任何问题可以在群里交流。");
            msg.setCreateTime(LocalDateTime.now());
            chatMessageRepository.save(msg);
            
            System.out.println(">>> [TestDataInitializer] Created test ChatGroup and Messages.");
        }

        System.out.println(">>> [TestDataInitializer] Test data initialization completed.");
    }
}
