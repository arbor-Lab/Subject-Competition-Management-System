package com.example.subject_competition_management_system.dto.ai;

import java.util.ArrayList;
import java.util.List;

public class SuggestedQuestionsResponse {

    private AiAssistantMode mode;
    private List<SuggestedQuestion> questions = new ArrayList<>();

    public AiAssistantMode getMode() {
        return mode;
    }

    public void setMode(AiAssistantMode mode) {
        this.mode = mode;
    }

    public List<SuggestedQuestion> getQuestions() {
        return questions;
    }

    public void setQuestions(List<SuggestedQuestion> questions) {
        this.questions = questions;
    }

    public static class SuggestedQuestion {
        private String label;
        private String prompt;
        private String contextTag;

        public SuggestedQuestion() {}

        public SuggestedQuestion(String label, String prompt, String contextTag) {
            this.label = label;
            this.prompt = prompt;
            this.contextTag = contextTag;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }

        public String getPrompt() {
            return prompt;
        }

        public void setPrompt(String prompt) {
            this.prompt = prompt;
        }

        public String getContextTag() {
            return contextTag;
        }

        public void setContextTag(String contextTag) {
            this.contextTag = contextTag;
        }
    }
}
