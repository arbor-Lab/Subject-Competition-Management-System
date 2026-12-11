package com.example.subject_competition_management_system.repository;

import com.example.subject_competition_management_system.entity.PeerEndorsement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PeerEndorsementRepository extends JpaRepository<PeerEndorsement, Long> {
    List<PeerEndorsement> findByRecipientUid(String recipientId);
    List<PeerEndorsement> findByRecipientUidAndExpertTagName(String recipientId, String skillTag);
    Optional<PeerEndorsement> findByEndorserUidAndRecipientUidAndExpertTagName(String endorserId, String recipientId, String skillTag);
    
    @Query("SELECT pe.expertTag.name, COUNT(pe) FROM PeerEndorsement pe WHERE pe.recipient.uid = :recipientId GROUP BY pe.expertTag.name")
    List<Object[]> countEndorsementsBySkill(String recipientId);
}
