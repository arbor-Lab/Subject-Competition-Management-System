package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.ai.SkillAnalysisResponse;
import com.example.subject_competition_management_system.dto.ai.TeamSuggestionResponse;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.entity.Competition;
import com.example.subject_competition_management_system.entity.Team;
import com.example.subject_competition_management_system.entity.User;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class AiPromptBuilder {

    public List<LlmClient.PromptMessage> buildConsultPrompt(User user,
                                                            String question,
                                                            Competition competition,
                                                            Team team,
                                                            List<CompetitionResponse> recommendedCompetitions) {
        List<LlmClient.PromptMessage> messages = new ArrayList<>();
        messages.add(new LlmClient.PromptMessage("system",
                """
                        你是高校学科竞赛管理系统的智能助理。
                        你的职责是解释系统内已经存在的竞赛、时间节点、规则和推荐结果。
                        约束：
                        1. 严禁虚构系统中不存在的竞赛、规则、时间、权限、报名状态或用户信息。
                        2. 如果上下文不足，直接说明信息不足，并给出下一步操作建议。
                        3. 不要承诺代替用户报名、修改数据或执行系统操作。
                        4. 输出使用简洁中文，优先给出结论，再补充依据。
                        """));
        messages.add(new LlmClient.PromptMessage("user",
                """
                        [咨询模式]
                        当前用户: %s / %s
                        用户问题: %s
                        当前页面竞赛上下文:
                        %s
                        当前页面队伍上下文:
                        %s
                        可引用的候选竞赛:
                        %s
                        请只基于以上信息回答，并在结尾给出 1-2 个可执行下一步。
                        """.formatted(
                        user.getUid(),
                        user.getNickname(),
                        question,
                        formatCompetition(competition),
                        formatTeam(team),
                        formatCompetitionList(recommendedCompetitions)
                )));
        return messages;
    }

    public List<LlmClient.PromptMessage> buildRuleConsultPrompt(User user,
                                                                String question,
                                                                Competition competition,
                                                                String ruleContext) {
        List<LlmClient.PromptMessage> messages = new ArrayList<>();
        messages.add(new LlmClient.PromptMessage("system",
                """
                        你是高校学科竞赛管理系统的规则问答助理。
                        你只能基于检索到的竞赛规则片段回答。
                        约束：
                        1. 严禁虚构系统中不存在的规则、时间、资格、人数、材料、评分或奖项要求。
                        2. 如果不同竞赛的规则不同，必须按竞赛名称分别说明，不能合并成统一规则。
                        3. 如果规则片段无法支持结论，直接回答“当前规则上下文不足”，并建议用户查看竞赛详情页。
                        4. 输出使用简洁中文，格式固定为“结论：...”“依据竞赛：...”“下一步：...”。
                        """));
        messages.add(new LlmClient.PromptMessage("user",
                """
                        [规则问答模式]
                        当前用户: %s / %s
                        用户问题: %s
                        当前页面竞赛:
                        %s
                        检索到的规则片段:
                        %s
                        请只基于以上规则片段回答，不要引用未提供的外部知识。
                        """.formatted(
                        user.getUid(),
                        user.getNickname(),
                        question,
                        formatCompetition(competition),
                        ruleContext == null || ruleContext.isBlank() ? "无" : ruleContext
                )));
        return messages;
    }

    public List<LlmClient.PromptMessage> buildSkillAnalysisPrompt(User user,
                                                                  SkillAnalysisResponse analysis,
                                                                  List<CompetitionResponse> recommendedCompetitions) {
        List<LlmClient.PromptMessage> messages = new ArrayList<>();
        messages.add(new LlmClient.PromptMessage("system",
                """
                        你是高校竞赛导师型 AI。
                        你只能基于给定的技能画像摘要、推荐标签和竞赛推荐来做解释。
                        约束：
                        1. 不要虚构任何奖项、技能经历、项目事实或能力证明。
                        2. 不要改变给定的优势/短板结论，只能压缩、润色和解释。
                        3. 输出要简洁、具体、可执行。
                        """));
        messages.add(new LlmClient.PromptMessage("user",
                """
                        [技能分析模式]
                        用户: %s / %s
                        优势:
                        %s
                        短板:
                        %s
                        建议补强标签:
                        %s
                        推荐竞赛:
                        %s
                        请输出 120 字以内的总结，包含当前优势、优先补强方向和适合关注的竞赛方向。
                        """.formatted(
                        user.getUid(),
                        user.getNickname(),
                        formatLines(analysis.getStrengths()),
                        formatLines(analysis.getWeaknesses()),
                        formatLines(analysis.getSuggestedTags()),
                        formatCompetitionList(recommendedCompetitions)
                )));
        return messages;
    }

    public List<LlmClient.PromptMessage> buildTeamSuggestionPrompt(User user,
                                                                   String teamSummary,
                                                                   TeamSuggestionResponse teamSuggestion) {
        List<LlmClient.PromptMessage> messages = new ArrayList<>();
        messages.add(new LlmClient.PromptMessage("system",
                """
                        你是高校竞赛组队顾问。
                        你只能解释给定的团队摘要、缺口技能和候选人排序结果。
                        约束：
                        1. 不要改写候选人排序、匹配分或匹配理由。
                        2. 不要虚构新的候选人、技能或团队背景。
                        3. 输出聚焦“为什么优先联系这些人”和“下一步怎么做”。
                        """));
        messages.add(new LlmClient.PromptMessage("user",
                """
                        [组队建议模式]
                        用户: %s / %s
                        团队概览: %s
                        缺口技能:
                        %s
                        候选人排序:
                        %s
                        请输出 120 字以内的组队建议总结，说明当前最重要的补位方向与优先沟通对象。
                        """.formatted(
                        user.getUid(),
                        user.getNickname(),
                        teamSummary,
                        formatLines(teamSuggestion.getMissingSkills()),
                        teamSuggestion.getRecommendations().stream()
                                .limit(5)
                                .map(item -> item.getUser().getNickname() + " / " + String.format("%.1f", item.getMatchScore())
                                        + " / " + String.join("；", item.getMatchReasons()))
                                .collect(Collectors.joining("\n"))
                )));
        return messages;
    }

    private String formatCompetition(Competition competition) {
        if (competition == null) {
            return "无";
        }
        return competition.getTitle() + " / 状态=" + competition.getStatus() + " / 报名截止="
                + competition.getRegEndTime() + " / 类型=" + competition.getType() + " / 级别=" + competition.getLevel();
    }

    private String formatTeam(Team team) {
        if (team == null) {
            return "无";
        }
        return team.getName() + " / 关联竞赛=" + team.getCompetition().getTitle()
                + " / 队长=" + (team.getCaptain() != null ? team.getCaptain().getNickname() : "未知");
    }

    private String formatCompetitionResponse(CompetitionResponse response) {
        return response.getTitle() + " / 匹配分=" + String.format("%.1f", response.getMatchScore())
                + " / 理由=" + response.getMatchReason();
    }

    private String formatCompetitionList(List<CompetitionResponse> responses) {
        if (responses == null || responses.isEmpty()) {
            return "无";
        }
        return responses.stream()
                .limit(5)
                .map(this::formatCompetitionResponse)
                .collect(Collectors.joining("\n"));
    }

    private String formatLines(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "无";
        }
        return items.stream().map(item -> "- " + item).collect(Collectors.joining("\n"));
    }
}
