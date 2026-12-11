package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.ai.AiChatRequest;
import com.example.subject_competition_management_system.dto.ai.AiChatResponse;
import com.example.subject_competition_management_system.dto.ai.SkillAnalysisResponse;
import com.example.subject_competition_management_system.dto.ai.TeamSuggestionResponse;
import com.example.subject_competition_management_system.dto.ai.SuggestedQuestionsResponse;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.AiAssistantFacade;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/ai-assistant")
public class AiAssistantController {

    private final AiAssistantFacade aiAssistantFacade;

    public AiAssistantController(AiAssistantFacade aiAssistantFacade) {
        this.aiAssistantFacade = aiAssistantFacade;
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(@AuthenticationPrincipal UserDetailsImpl userDetails,
                                               @Valid @RequestBody AiChatRequest request) {
        return ResponseEntity.ok(aiAssistantFacade.chat(userDetails.getUid(), request));
    }

    @GetMapping("/profile-analysis")
    public ResponseEntity<SkillAnalysisResponse> getProfileAnalysis(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(aiAssistantFacade.getProfileAnalysis(userDetails.getUid()));
    }

    @GetMapping("/team-suggestions")
    public ResponseEntity<TeamSuggestionResponse> getTeamSuggestions(@AuthenticationPrincipal UserDetailsImpl userDetails,
                                                                     @RequestParam(required = false) Long teamId) {
        return ResponseEntity.ok(aiAssistantFacade.getTeamSuggestions(userDetails.getUid(), teamId));
    }

    @GetMapping("/suggested-questions")
    public ResponseEntity<SuggestedQuestionsResponse> getSuggestedQuestions(
            @AuthenticationPrincipal UserDetailsImpl userDetails,
            @RequestParam(required = false) Long competitionId,
            @RequestParam(required = false) Long teamId) {
        return ResponseEntity.ok(aiAssistantFacade.getSuggestedQuestions(userDetails.getUid(), competitionId, teamId));
    }
}
