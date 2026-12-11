package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.entity.PeerEndorsement;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.repository.PeerEndorsementRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import com.example.subject_competition_management_system.utils.UserNameUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class EndorsementService {

    @Autowired
    private PeerEndorsementRepository peerEndorsementRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private ExpertTagRepository expertTagRepository;

    @Autowired
    private NotificationService notificationService;

    @Transactional
    public void endorse(String endorserId, String recipientId, String skillTag, Long competitionId, String comment) {
        if (endorserId.equals(recipientId)) {
            throw new RuntimeException("不能为自己背书");
        }

        // 验证两人是否在同一个队伍（在指定竞赛中）
        if (competitionId != null) {
            boolean inSameTeam = teamMemberRepository.existsByCompetitionIdAndTwoUsers(competitionId, endorserId, recipientId);
            if (!inSameTeam) {
                throw new RuntimeException("只能为同一个竞赛队伍的队友进行技能背书");
            }
        }

        String normalizedSkillTag = skillTag == null ? "" : skillTag.trim();
        if (normalizedSkillTag.isEmpty()) {
            throw new RuntimeException("技能标签不能为空");
        }

        Optional<PeerEndorsement> existing = peerEndorsementRepository
                .findByEndorserUidAndRecipientUidAndExpertTagName(endorserId, recipientId, normalizedSkillTag);
        if (existing.isPresent()) {
            throw new RuntimeException("您已经为该同学的这项技能背书过了");
        }

        User endorser = userRepository.findByUid(endorserId).orElseThrow();
        User recipient = userRepository.findByUid(recipientId).orElseThrow();
        ExpertTag expertTag = expertTagRepository.findByName(normalizedSkillTag).orElseGet(() -> {
            ExpertTag created = new ExpertTag();
            created.setName(normalizedSkillTag);
            created.setGroupName("技能");
            created.setDescription("由技能背书自动补录的标签");
            return expertTagRepository.save(created);
        });
        
        PeerEndorsement endorsement = new PeerEndorsement();
        endorsement.setEndorser(endorser);
        endorsement.setRecipient(recipient);
        endorsement.setExpertTag(expertTag);
        endorsement.setComment(comment);
        
        if (competitionId != null) {
            competitionRepository.findById(competitionId).ifPresent(endorsement::setCompetition);
        }

        peerEndorsementRepository.save(endorsement);

        // 通知被背书人
        notificationService.sendNotification(
            recipientId,
            "ENDORSEMENT",
            "获得技能背书",
            UserNameUtils.resolveDisplayName(endorser) + " 为您的技能 [" + normalizedSkillTag + "] 进行了背书点赞！"
        );
    }
}
