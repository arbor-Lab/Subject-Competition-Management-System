package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.SystemAssistantInitializer;
import com.example.subject_competition_management_system.dto.ai.AiReferenceDto;
import com.example.subject_competition_management_system.dto.ai.AiChatResponse;
import com.example.subject_competition_management_system.dto.ai.SkillAnalysisResponse;
import com.example.subject_competition_management_system.dto.ai.TeamSuggestionResponse;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.entity.ChatMessage;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.User;
import com.example.subject_competition_management_system.entity.UserProfile;
import com.example.subject_competition_management_system.repository.ChatMessageRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AiAssistantService {

    private final UserRepository userRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatService chatService;
    private final ObjectMapper objectMapper;

    public AiAssistantService(UserRepository userRepository,
                              ChatMessageRepository chatMessageRepository,
                              ChatService chatService,
                              ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.chatService = chatService;
        this.objectMapper = objectMapper;
    }

    public String buildConsultFallbackResponse(String content,
                                               Competition competition,
                                               List<CompetitionResponse> recommendedCompetitions) {
        // 回退文案尽量利用现有系统上下文，避免在模型不可用时返回完全空泛的提示。
        String normalized = content == null ? "" : content.toLowerCase();

        if (normalized.contains("你好") || normalized.contains("hello") || normalized.contains("hi")) {
            return "你好！我是 SCMS 系统智能助手。我可以帮你了解竞赛信息、分析技能画像，并给出组队建议。";
        }

        if (competition != null) {
            return "你当前关注的竞赛是“" + competition.getTitle() + "”。它当前状态为 " + competition.getStatus()
                    + "，报名截止时间为 " + competition.getRegEndTime()
                    + "。建议优先查看竞赛详情页中的规则、时间节点和队伍人数要求。";
        }

        if (normalized.contains("竞赛") || normalized.contains("比赛")) {
            if (recommendedCompetitions != null && !recommendedCompetitions.isEmpty()) {
                String titles = recommendedCompetitions.stream()
                        .limit(3)
                        .map(CompetitionResponse::getTitle)
                        .collect(Collectors.joining("、"));
                return "结合你当前画像，系统建议优先关注：" + titles + "。如需进一步筛选，可到竞赛列表按状态、类型和院系查看。";
            }
            return "你可以前往竞赛列表查看开放中的竞赛，并结合报名时间、类型和人数限制做筛选。";
        }

        if (normalized.contains("队友") || normalized.contains("组队") || normalized.contains("招募")) {
            return "如果你准备组队，建议先完善技能标签，再到招募广场查看队伍，或者在我的队伍中发布明确的招募需求。";
        }

        if (normalized.contains("评审") || normalized.contains("评分")) {
            return "评审通常在竞赛结束后按竞赛配置自动进入。你可以在作品和评审相关页面查看评审状态与结果。";
        }

        return "我会优先基于系统内已有的竞赛、队伍和用户画像数据回答。你也可以直接问我竞赛咨询、技能分析或组队建议相关问题。";
    }

    public String buildRuleConsultFallbackResponse(String content,
                                                   Competition competition,
                                                   List<AiReferenceDto> ruleReferences) {
        // 规则问答优先基于检索片段回答，并明确提示用户继续核对完整规则页。
        if (ruleReferences == null || ruleReferences.isEmpty()) {
            if (competition != null) {
                return "当前规则上下文不足。建议先打开“" + competition.getTitle()
                        + "”详情页查看完整规则，或在提问时补充更具体的条件。";
            }
            return "当前规则上下文不足。建议在问题中补充竞赛名称、人数条件或报名要求关键词，再重新提问。";
        }

        if (ruleReferences.size() == 1) {
            AiReferenceDto reference = ruleReferences.get(0);
            return "根据“" + reference.getTitle() + "”的规则片段，" + reference.getDescription()
                    + "。建议继续查看该竞赛详情页中的完整规则说明，确认是否还有补充条件。";
        }

        String summaries = ruleReferences.stream()
                .limit(3)
                .map(reference -> reference.getTitle() + "：" + reference.getDescription())
                .collect(Collectors.joining("；"));
        return "目前检索到这些可能相关的竞赛规则：" + summaries
                + "。不同竞赛要求可能不同，建议逐个打开详情页核对，不要把它们视为同一条统一规则。";
    }

    public String buildSkillAnalysisFallback(UserProfile profile,
                                             SkillAnalysisResponse analysis,
                                             List<CompetitionResponse> recommendedCompetitions) {
        // 这里拼装的是可直接展示给前端的兜底摘要，不再返回结构化字段。
        String strengths = analysis.getStrengths().isEmpty() ? "当前尚无明显优势标签" : String.join("、", analysis.getStrengths());
        String weaknesses = analysis.getWeaknesses().isEmpty() ? "暂无明显短板" : String.join("；", analysis.getWeaknesses());
        String competitions = recommendedCompetitions.isEmpty()
                ? "当前暂无明确竞赛推荐结果"
                : "适合重点关注 " + recommendedCompetitions.stream().limit(3).map(CompetitionResponse::getTitle).collect(Collectors.joining("、"));
        return "从系统画像来看，你当前的主要优势集中在 " + strengths + "。需要优先补强的方面包括：" + weaknesses
                + "。" + competitions + "。建议继续完善技能标签与竞赛项目经历，提升推荐准确度；队友背书将作为协作信誉展示在个人技能画像中。";
    }

    public String buildTeamSuggestionFallback(Team team, TeamSuggestionResponse suggestion) {
        if (suggestion.getRecommendations().isEmpty()) {
            return "当前队伍“" + team.getName() + "”还缺少足够的招募上下文。建议先明确岗位需求和技能缺口，再生成更稳定的组队建议。";
        }
        String gap = suggestion.getMissingSkills().isEmpty() ? "通用协作能力" : String.join("、", suggestion.getMissingSkills());
        String topCandidate = suggestion.getRecommendations().get(0).getUser().getNickname();
        return "队伍“" + team.getName() + "”当前优先需要补齐 " + gap + " 相关能力。现有候选人中，“" + topCandidate
                + "”的综合匹配度最高，建议优先沟通前 3 名候选人，并结合经历和分工做二次筛选。";
    }

    @Transactional
    public ChatMessage saveUserMessage(String userId, String content, Long replyToId) {
        User sender = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("发送者不存在"));
        User assistant = getAssistant();

        ChatMessage message = new ChatMessage();
        message.setSender(sender);
        message.setReceiver(assistant);
        message.setContent(content);
        message.setCreateTime(LocalDateTime.now());

        // 若用户是在追问某条消息，则保留 replyTo 关系，便于前端串联上下文。
        if (replyToId != null) {
            chatMessageRepository.findById(replyToId).ifPresent(message::setReplyTo);
        }

        return chatMessageRepository.save(message);
    }

    @Transactional
    public ChatMessage sendAssistantMessage(String userId, AiChatResponse response) {
        User assistant = getAssistant();
        User receiver = userRepository.findByUid(userId)
                .orElseThrow(() -> new RuntimeException("接收者不存在"));

        ChatMessage message = new ChatMessage();
        message.setSender(assistant);
        message.setReceiver(receiver);
        message.setContent(response.getReply());
        // 保留完整 AI 载荷，后续可以支持引用来源、按钮动作或调试追踪。
        message.setAiPayload(serializeResponse(response));
        message.setCreateTime(LocalDateTime.now());

        ChatMessage saved = chatMessageRepository.save(message);
        // 保存后立即推送，保证聊天界面无需刷新即可看到助手回复。
        chatService.pushChatMessage(saved);
        return saved;
    }

    private User getAssistant() {
        return userRepository.findByUid(SystemAssistantInitializer.ASSISTANT_UID)
                .orElseThrow(() -> new RuntimeException("系统助手账号不存在"));
    }

    private String serializeResponse(AiChatResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("AI 响应序列化失败", ex);
        }
    }
}
