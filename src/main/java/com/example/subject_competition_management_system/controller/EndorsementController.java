package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.response.MessageResponse;
import com.example.subject_competition_management_system.security.SecurityUtils;
import com.example.subject_competition_management_system.service.EndorsementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/endorsements")
public class EndorsementController {

    @Autowired
    private EndorsementService endorsementService;

    @PostMapping
    public ResponseEntity<?> endorse(@RequestBody EndorseRequest request) {
        String currentUserId = SecurityUtils.getCurrentUserId();
        endorsementService.endorse(
            currentUserId, 
            request.getRecipientId(), 
            request.getSkillTag(), 
            request.getCompetitionId(), 
            request.getComment()
        );
        return ResponseEntity.ok(new MessageResponse("背书成功"));
    }

    public static class EndorseRequest {
        private String recipientId;
        private String skillTag;
        private Long competitionId;
        private String comment;

        public String getRecipientId() { return recipientId; }
        public void setRecipientId(String recipientId) { this.recipientId = recipientId; }
        public String getSkillTag() { return skillTag; }
        public void setSkillTag(String skillTag) { this.skillTag = skillTag; }
        public Long getCompetitionId() { return competitionId; }
        public void setCompetitionId(Long competitionId) { this.competitionId = competitionId; }
        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
    }
}
