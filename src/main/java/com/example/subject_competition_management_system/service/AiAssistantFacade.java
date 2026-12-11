package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.SystemAssistantInitializer;
import com.example.subject_competition_management_system.dto.ai.*;
import com.example.subject_competition_management_system.dto.competition.CompetitionResponse;
import com.example.subject_competition_management_system.dto.recommendation.TeammateRecommendationResponse;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.CompetitionRepository;
import com.example.subject_competition_management_system.repository.PeerEndorsementRepository;
import com.example.subject_competition_management_system.repository.TeamMemberRepository;
import com.example.subject_competition_management_system.repository.TeamRecruitmentRepository;
import com.example.subject_competition_management_system.repository.TeamRepository;
import com.example.subject_competition_management_system.repository.UserProfileRepository;
import com.example.subject_competition_management_system.repository.UserRepository;
import com.example.subject_competition_management_system.repository.WorkRepository;
import com.example.subject_competition_management_system.repository.ReviewRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AiAssistantFacade {

    private static final int MAX_RULE_MATCHES = 3;
    private static final int MAX_RULE_SNIPPETS_PER_COMPETITION = 2;
    private static final int MAX_RULE_SNIPPET_LENGTH = 160;
    private static final Pattern PEOPLE_COUNT_PATTERN = Pattern.compile("(\\d+)\\s*人");
    private static final Pattern TITLE_PATTERN = Pattern.compile("《([^》]{1,30})》");
    private static final List<String> RULE_QUESTION_HINTS = List.of(
            "规则", "要求", "条件", "资格", "报名", "截止", "组队", "队伍", "人数", "几人",
            "成员", "参赛", "参加", "作品", "提交", "上传", "材料", "附件", "评审", "评分", "奖项"
    );

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CompetitionRepository competitionRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamRecruitmentRepository teamRecruitmentRepository;
    private final PeerEndorsementRepository peerEndorsementRepository;
    private final WorkRepository workRepository;
    private final ReviewRepository reviewRepository;
    private final RecommendationService recommendationService;
    private final AiAssistantService aiAssistantService;
    private final LlmClient llmClient;
    private final AiPromptBuilder aiPromptBuilder;
    private final MeterRegistry meterRegistry;

    public AiAssistantFacade(UserRepository userRepository,
                             UserProfileRepository userProfileRepository,
                             CompetitionRepository competitionRepository,
                             TeamRepository teamRepository,
                             TeamMemberRepository teamMemberRepository,
                             TeamRecruitmentRepository teamRecruitmentRepository,
                             PeerEndorsementRepository peerEndorsementRepository,
                             WorkRepository workRepository,
                             ReviewRepository reviewRepository,
                             RecommendationService recommendationService,
                             AiAssistantService aiAssistantService,
                             LlmClient llmClient,
                             AiPromptBuilder aiPromptBuilder,
                             MeterRegistry meterRegistry) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.competitionRepository = competitionRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamRecruitmentRepository = teamRecruitmentRepository;
        this.peerEndorsementRepository = peerEndorsementRepository;
        this.workRepository = workRepository;
        this.reviewRepository = reviewRepository;
        this.recommendationService = recommendationService;
        this.aiAssistantService = aiAssistantService;
        this.llmClient = llmClient;
        this.aiPromptBuilder = aiPromptBuilder;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public AiChatResponse chat(String userId, AiChatRequest request) {
        User user = getUser(userId);
        AiAssistantMode mode = request.getMode() == null ? AiAssistantMode.CONSULT : request.getMode();
        validateModePermission(user, mode);

        aiAssistantService.saveUserMessage(userId, request.getMessage(), null);

        AiChatResponse response = switch (mode) {
            case SKILL_ANALYSIS -> buildSkillAnalysisChat(user);
            case TEAM_SUGGESTION -> buildTeamSuggestionChat(user, request.getTeamId());
            case CONSULT -> buildConsultChat(user, request.getMessage(), request.getCompetitionId(), request.getTeamId());
        };

        aiAssistantService.sendAssistantMessage(userId, response);
        recordResponseMetrics("chat", mode, response.getResponseSource(), response.isDegraded());
        return response;
    }

    @Transactional(readOnly = true)
    public SkillAnalysisResponse getProfileAnalysis(String userId) {
        User user = getUser(userId);
        validateModePermission(user, AiAssistantMode.SKILL_ANALYSIS);
        SkillAnalysisResponse response = buildSkillAnalysis(user);
        recordResponseMetrics("profile-analysis", AiAssistantMode.SKILL_ANALYSIS, response.getResponseSource(), response.isDegraded());
        return response;
    }

    @Transactional(readOnly = true)
    public TeamSuggestionResponse getTeamSuggestions(String userId, Long teamId) {
        User user = getUser(userId);
        validateModePermission(user, AiAssistantMode.TEAM_SUGGESTION);
        TeamSuggestionResponse response = buildTeamSuggestion(user, teamId);
        recordResponseMetrics("team-suggestions", AiAssistantMode.TEAM_SUGGESTION, response.getResponseSource(), response.isDegraded());
        return response;
    }

    @Transactional(readOnly = true)
    public SuggestedQuestionsResponse getSuggestedQuestions(String userId, Long competitionId, Long teamId) {
        User user = getUser(userId);
        Competition competition = competitionId != null ? competitionRepository.findById(competitionId).orElse(null) : null;
        Team team = resolveTeamForQuestions(user.getUid(), teamId);

        SuggestedQuestionsResponse response = new SuggestedQuestionsResponse();
        response.setMode(team != null ? AiAssistantMode.TEAM_SUGGESTION : AiAssistantMode.CONSULT);
        response.setQuestions(buildContextQuestions(user, competition, team));
        return response;
    }

    private Team resolveTeamForQuestions(String userId, Long teamId) {
        if (teamId != null) {
            return teamRepository.findById(teamId).orElse(null);
        }
        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        return memberships.isEmpty() ? null : memberships.get(0).getTeam();
    }

    private List<SuggestedQuestionsResponse.SuggestedQuestion> buildContextQuestions(
            User user, Competition competition, Team team) {
        List<SuggestedQuestionsResponse.SuggestedQuestion> questions = new ArrayList<>();

        if (team != null) {
            Competition teamComp = team.getCompetition();
            String teamStatus = team.getStatus();
            String compStatus = teamComp != null ? teamComp.getStatus() : null;

            if (isGathering(teamStatus) || isRegistration(compStatus, teamStatus)) {
                questions.add(q("当前队伍缺什么技能的队友？", "请分析当前队伍「" + team.getName() + "」的技能缺口，说明最需要补充什么能力的队友。", "组队分析"));
                questions.add(q("哪些候选人最匹配我们的缺口？", "请基于队伍「" + team.getName() + "」的当前配置，推荐最匹配的候选人。", "候选人推荐"));
            }

            if (isCompeting(teamStatus, compStatus)) {
                questions.add(q("当前阶段最该注意什么？", "队伍「" + team.getName() + "」正在参赛，请结合竞赛「" + teamComp.getTitle() + "」的规则，提示当前阶段最该关注的事项。", "参赛指导"));
                if (hasWorks(team)) {
                    questions.add(q("作品提交前还有什么需要完善的？", "请结合竞赛「" + teamComp.getTitle() + "」的评审维度，分析队伍「" + team.getName() + "」当前作品可以如何优化。", "作品完善"));
                }
            }

            if (isReviewing(compStatus) && hasWorks(team)) {
                questions.add(q("评审通常关注哪些维度？", "请结合竞赛「" + teamComp.getTitle() + "」的规则，分析评审可能关注的关键维度。", "评审预期"));
            }

            if (isEnded(teamStatus, compStatus)) {
                questions.add(q("复盘：队伍有哪些优缺点？", "请分析队伍「" + team.getName() + "」在竞赛「" + teamComp.getTitle() + "」中的表现，结合队伍配置指出优势和不足。", "赛后复盘"));
                if (team.getAward() != null && !team.getAward().isBlank()) {
                    questions.add(q("获奖复盘：成功的关键因素？", "队伍「" + team.getName() + "」获得了" + team.getAward() + "，请分析成功的关键因素。", "获奖分析"));
                }
                if (hasReviews(team)) {
                    questions.add(q("评委给出了哪些评价？", "请整理队伍「" + team.getName() + "」收到的评委反馈，提炼改进方向。", "评委反馈"));
                }
            }

            if (team.getIsRecruiting() != null && team.getIsRecruiting()) {
                questions.add(q("如何优化招募描述吸引合适候选人？", "请基于队伍「" + team.getName() + "」的目标竞赛和现有配置，给出招募优化建议。", "招募优化"));
            }
        }

        if (competition != null && team == null) {
            String compStatus = competition.getStatus();
            if (Competition.STATUS_REGISTRATION.equals(compStatus)) {
                questions.add(q("这个竞赛的报名条件是什么？", "请说明「" + competition.getTitle() + "」的报名条件、时间节点和组队要求。", "报名须知"));
                questions.add(q("我适合参加这个竞赛吗？", "请结合我的技能画像，分析我是否适合参加「" + competition.getTitle() + "」。", "参赛匹配"));
            }
            if (Competition.STATUS_ONGOING.equals(compStatus) || Competition.STATUS_REVIEWING.equals(compStatus)) {
                questions.add(q("这个竞赛的评审规则是什么？", "请解读「" + competition.getTitle() + "」的评审规则和评分标准。", "评审规则"));
            }
        }

        if (questions.isEmpty() && team == null && competition == null) {
            questions.add(q("最近有哪些适合我的竞赛？", "请结合我的技能画像，推荐适合关注的竞赛。", "竞赛推荐"));
            questions.add(q("如何提升我的技能画像？", "请分析我的技能短板，并给出提升建议。", "技能提升"));
            questions.add(q("组队时应该注意什么？", "请给出组队时选择队友和分工的建议。", "组队指南"));
        }

        return questions;
    }

    private SuggestedQuestionsResponse.SuggestedQuestion q(String label, String prompt, String contextTag) {
        return new SuggestedQuestionsResponse.SuggestedQuestion(label, prompt, contextTag);
    }

    private boolean isGathering(String teamStatus) {
        return Team.STATUS_GATHERING.equals(teamStatus) || Team.STATUS_NOT_REGISTERED.equals(teamStatus);
    }

    private boolean isRegistration(String compStatus, String teamStatus) {
        return Competition.STATUS_REGISTRATION.equals(compStatus)
                && (Team.STATUS_REGISTERED.equals(teamStatus) || Team.STATUS_PENDING_APPROVAL.equals(teamStatus));
    }

    private boolean isCompeting(String teamStatus, String compStatus) {
        return (Team.STATUS_COMPETING.equals(teamStatus) || Team.STATUS_REGISTERED.equals(teamStatus))
                && (Competition.STATUS_ONGOING.equals(compStatus) || Competition.STATUS_PREPARING.equals(compStatus));
    }

    private boolean isReviewing(String compStatus) {
        return Competition.STATUS_REVIEWING.equals(compStatus);
    }

    private boolean isEnded(String teamStatus, String compStatus) {
        return Team.STATUS_ENDED.equals(teamStatus)
                || Competition.STATUS_RESULT_ANNOUNCED.equals(compStatus)
                || Competition.STATUS_ENDED.equals(compStatus);
    }

    private boolean hasWorks(Team team) {
        return workRepository.findByTeamId(team.getId()).isPresent();
    }

    private boolean hasReviews(Team team) {
        return workRepository.findByTeamId(team.getId())
                .map(w -> !reviewRepository.findByWorkId(w.getId()).isEmpty())
                .orElse(false);
    }

    private AiChatResponse buildConsultChat(User user, String question, Long competitionId, Long teamId) {
        Competition competition = competitionId == null ? null : competitionRepository.findById(competitionId)
                .orElseThrow(() -> new RuntimeException("竞赛不存在"));
        Team team = null;
        if (teamId != null) {
            team = teamRepository.findById(teamId).orElseThrow(() -> new RuntimeException("队伍不存在"));
            ensureTeamAccessible(user.getUid(), team);
        }
        List<CompetitionResponse> recommendedCompetitions = safeRecommendedCompetitions(user.getUid());
        boolean ruleQuestion = isRuleQuestion(question);

        AiChatResponse response = new AiChatResponse();
        initializeChatResponse(response, AiAssistantMode.CONSULT);

        if (ruleQuestion) {
            List<CompetitionRuleMatch> ruleMatches = findRuleMatches(question, competition);
            List<AiReferenceDto> references = buildRuleReferences(competition, ruleMatches);
            response.setReferences(references);
            response.setSuggestions(buildRuleConsultSuggestions(competition, ruleMatches));

            String fallback = aiAssistantService.buildRuleConsultFallbackResponse(question, competition, references);
            if (ruleMatches.isEmpty()) {
                response.setReply(fallback);
                return response;
            }

            LlmClient.CompletionResult completion = llmClient.complete(
                    aiPromptBuilder.buildRuleConsultPrompt(user, question, competition, formatRuleContext(ruleMatches))
            );
            response.setReply(resolveReply(completion, fallback));
            applyCompletion(response, completion);
            return response;
        }

        String fallback = aiAssistantService.buildConsultFallbackResponse(question, competition, recommendedCompetitions);
        LlmClient.CompletionResult completion = llmClient.complete(
                aiPromptBuilder.buildConsultPrompt(user, question, competition, team, recommendedCompetitions)
        );

        response.setReply(resolveReply(completion, fallback));
        response.setReferences(buildCompetitionReferences(competition, recommendedCompetitions));
        response.setSuggestions(buildConsultSuggestions(competition, recommendedCompetitions));
        applyCompletion(response, completion);
        return response;
    }

    private AiChatResponse buildSkillAnalysisChat(User user) {
        SkillAnalysisResponse analysis = buildSkillAnalysis(user);
        AiChatResponse response = new AiChatResponse();
        initializeChatResponse(response, AiAssistantMode.SKILL_ANALYSIS);
        response.setReply(analysis.getSummary());
        response.setReferences(analysis.getReferences());
        response.setSuggestions(analysis.getProfileCompletionSuggestions());
        response.setSkillAnalysis(analysis);
        applySharedMetadata(response, analysis.getResponseSource(), analysis.isDegraded(), analysis.getWarning());
        return response;
    }

    private AiChatResponse buildTeamSuggestionChat(User user, Long teamId) {
        TeamSuggestionResponse suggestion;
        try {
            suggestion = buildTeamSuggestion(user, teamId);
        } catch (MultiTeamException ex) {
            AiChatResponse ambigResponse = new AiChatResponse();
            initializeChatResponse(ambigResponse, AiAssistantMode.TEAM_SUGGESTION);
            ambigResponse.setReply("你当前参与了多个队伍，请选择要咨询的队伍：");
            ambigResponse.setDegraded(true);
            ambigResponse.setWarning("多队伍歧义");
            ambigResponse.setTeamOptions(ex.getMemberships().stream()
                    .map(tm -> new AiChatResponse.TeamOptionDto(
                            tm.getTeam().getId(),
                            tm.getTeam().getName(),
                            tm.getTeam().getCompetition().getTitle()
                    ))
                    .toList());
            return ambigResponse;
        }
        AiChatResponse response = new AiChatResponse();
        initializeChatResponse(response, AiAssistantMode.TEAM_SUGGESTION);
        response.setReply(suggestion.getSummary());
        response.setReferences(suggestion.getReferences());
        response.setSuggestions(suggestion.getNextSteps());
        response.setTeamSuggestion(suggestion);
        applySharedMetadata(response, suggestion.getResponseSource(), suggestion.isDegraded(), suggestion.getWarning());
        return response;
    }

    private SkillAnalysisResponse buildSkillAnalysis(User user) {
        UserProfile profile = userProfileRepository.findByUserId(user.getUid()).orElse(null);
        SkillAnalysisResponse response = new SkillAnalysisResponse();
        initializeResponse(response);
        if (profile == null) {
            response.setSummary("当前尚未建立完整个人画像。建议先完善院系、专业、技能标签和项目经历后再进行能力分析。");
            response.setWeaknesses(List.of("缺少个人画像数据"));
            response.setProfileCompletionSuggestions(List.of("完善个人资料", "补充技能标签", "录入获奖或项目经历"));
            return response;
        }

        Map<String, Integer> skillLevels = new HashMap<>();
        Map<String, Integer> skillXp = new HashMap<>();
        Map<String, Integer> endorsements = new HashMap<>();
        Set<String> verifiedTags = new HashSet<>();
        List<String> recommendedTags = new ArrayList<>();
        recommendationService.populateSkillProfile(
                user.getUid(),
                profile,
                skillLevels::putAll,
                skillXp::putAll,
                endorsements::putAll,
                verifiedTags::addAll,
                recommendedTags::addAll
        );

        List<String> strengths = profile.getUserExpertTags().stream()
                .sorted(Comparator.comparingInt(UserExpertTag::getXp).reversed())
                .limit(4)
                .map(ut -> ut.getExpertTag().getName() + "（XP " + ut.getXp() + "）")
                .collect(Collectors.toList());
        if (strengths.isEmpty()) {
            strengths = List.of("尚未形成明显的技能优势标签");
        }

        List<String> weaknesses = new ArrayList<>();
        if (profile.getUserExpertTags().size() < 3) {
            weaknesses.add("技能标签覆盖较少，画像颗粒度偏粗");
        }
        if (profile.getAwards() == null || profile.getAwards().isEmpty()) {
            weaknesses.add("系统内缺少获奖或成果记录");
        }
        if (peerEndorsementRepository.findByRecipientUid(user.getUid()).isEmpty()) {
            weaknesses.add("缺少队友背书，社交可信度较弱");
        }
        if (profile.getIntroduction() == null || profile.getIntroduction().isBlank()) {
            weaknesses.add("个人介绍为空，影响队友判断协作风格");
        }
        if (weaknesses.isEmpty()) {
            weaknesses.add("画像完整度较高，可继续通过比赛经历强化标签深度");
        }

        List<String> completionSuggestions = new ArrayList<>();
        if (profile.getIntroduction() == null || profile.getIntroduction().isBlank()) {
            completionSuggestions.add("补充个人简介，说明擅长方向和参赛经历");
        }
        if (profile.getAwards() == null || profile.getAwards().isEmpty()) {
            completionSuggestions.add("录入历史获奖和项目成果，提升画像可信度");
        }
        if (profile.getUserExpertTags().size() < 3) {
            completionSuggestions.add("增加 2-3 个核心技能标签，提升推荐准确度");
        }
        if (completionSuggestions.isEmpty()) {
            completionSuggestions.add("保持画像更新，并持续沉淀可验证的项目成果");
        }

        List<CompetitionResponse> recommendedCompetitions = safeRecommendedCompetitions(user.getUid());
        List<String> suitableTypes = recommendedCompetitions.stream()
                .map(CompetitionResponse::getType)
                .filter(Objects::nonNull)
                .distinct()
                .limit(4)
                .collect(Collectors.toList());

        response.setStrengths(strengths);
        response.setWeaknesses(weaknesses);
        response.setSuggestedTags(recommendedTags.stream().distinct().limit(5).collect(Collectors.toList()));
        response.setSuitableCompetitionTypes(suitableTypes);
        response.setProfileCompletionSuggestions(completionSuggestions);
        response.setReferences(buildSkillReferences(profile, recommendedCompetitions));

        String fallback = aiAssistantService.buildSkillAnalysisFallback(profile, response, recommendedCompetitions);
        LlmClient.CompletionResult completion = llmClient.complete(
                aiPromptBuilder.buildSkillAnalysisPrompt(user, response, recommendedCompetitions)
        );
        response.setSummary(resolveReply(completion, fallback));
        applyCompletion(response, completion);
        return response;
    }

    private TeamSuggestionResponse buildTeamSuggestion(User user, Long teamId) {
        Team team = resolveTeamContext(user.getUid(), teamId);
        ensureTeamAccessible(user.getUid(), team);

        TeamSuggestionResponse response = new TeamSuggestionResponse();
        response.setTeamId(team.getId());

        List<TeamRecruitment> openRecruitments = teamRecruitmentRepository.findByTeamIdAndStatus(team.getId(), 1);
        TeamRecruitment recruitment = openRecruitments.isEmpty() ? null : openRecruitments.get(0);
        if (recruitment != null) {
            response.setRecruitmentId(recruitment.getId());
            response.setMissingSkills(new ArrayList<>(recruitment.getRequiredTags()));
            response.setRecommendations(recommendationService.getRecommendedTeammates(recruitment.getId()));
        } else {
            response.setMissingSkills(team.getCompetition().getExpertTags().stream()
                    .map(ExpertTag::getName)
                    .limit(5)
                    .collect(Collectors.toList()));
            response.setRecommendations(Collections.emptyList());
        }

        List<String> nextSteps = new ArrayList<>();
        if (response.getRecommendations().isEmpty()) {
            nextSteps.add("先发布或完善招募需求，明确缺口技能");
            nextSteps.add("补充团队成员技能标签后再生成推荐");
        } else {
            nextSteps.add("优先联系前 3 名候选人，结合匹配理由做沟通");
            nextSteps.add("在招募描述中明确当前最缺的技能和职责");
            nextSteps.add("结合候选人的背书与获奖经历做二次筛选");
        }
        response.setNextSteps(nextSteps);
        response.setReferences(buildTeamReferences(team, response));

        String teamSummary = buildTeamSummary(team);
        String fallback = aiAssistantService.buildTeamSuggestionFallback(team, response);
        initializeResponse(response);
        LlmClient.CompletionResult completion = llmClient.complete(
                aiPromptBuilder.buildTeamSuggestionPrompt(user, teamSummary, response)
        );
        response.setSummary(resolveReply(completion, fallback));
        applyCompletion(response, completion);
        return response;
    }

    private User getUser(String userId) {
        return userRepository.findByUid(userId).orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    private void validateModePermission(User user, AiAssistantMode mode) {
        Set<String> roles = user.getRoles().stream().map(Role::getRoleCode).collect(Collectors.toSet());
        if (mode == AiAssistantMode.TEAM_SUGGESTION && !roles.contains("ROLE_STUDENT")) {
            throw new RuntimeException("当前角色暂不支持组队建议");
        }
        if (mode == AiAssistantMode.SKILL_ANALYSIS
                && !(roles.contains("ROLE_STUDENT") || roles.contains("ROLE_TEACHER") || roles.contains("ROLE_EXPERT"))) {
            throw new RuntimeException("当前角色暂不支持技能分析");
        }
    }

    private List<CompetitionResponse> safeRecommendedCompetitions(String userId) {
        try {
            List<CompetitionResponse> recommendedCompetitions = recommendationService.getRecommendedCompetitions(userId);
            return recommendedCompetitions == null ? Collections.emptyList() : recommendedCompetitions;
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private boolean isRuleQuestion(String question) {
        String normalized = normalizeSearchText(question);
        if (normalized.isBlank()) {
            return false;
        }
        if (RULE_QUESTION_HINTS.stream().anyMatch(normalized::contains)) {
            return true;
        }
        return PEOPLE_COUNT_PATTERN.matcher(question == null ? "" : question).find();
    }

    private List<CompetitionRuleMatch> findRuleMatches(String question, Competition currentCompetition) {
        List<String> keywords = extractRuleKeywords(question);
        if (keywords.isEmpty()) {
            return Collections.emptyList();
        }

        List<Competition> candidates = new ArrayList<>();
        if (currentCompetition != null) {
            candidates.add(currentCompetition);
        }
        // 规则匹配只需要在办/未结束的竞赛，改为数据库侧过滤，避免全表拉取含长文本的规则列
        competitionRepository.findActiveCompetitions(null).stream()
                .filter(item -> currentCompetition == null || !Objects.equals(item.getId(), currentCompetition.getId()))
                .forEach(candidates::add);

        return candidates.stream()
                .map(item -> buildRuleMatch(item, question, keywords,
                        currentCompetition != null && Objects.equals(currentCompetition.getId(), item.getId())))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(CompetitionRuleMatch::score).reversed()
                        .thenComparing(match -> match.competition().getCreateTime(), Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(MAX_RULE_MATCHES)
                .collect(Collectors.toList());
    }

    private CompetitionRuleMatch buildRuleMatch(Competition competition,
                                                String question,
                                                List<String> keywords,
                                                boolean prioritizeCurrentCompetition) {
        List<RuleSnippet> snippets = new ArrayList<>();
        collectSnippets(competition.getDescription(), "简介", question, keywords, 0.9, snippets);
        collectSnippets(competition.getRules(), "规则", question, keywords, 1.2, snippets);
        if (snippets.isEmpty()) {
            return null;
        }

        List<RuleSnippet> topSnippets = snippets.stream()
                .sorted(Comparator.comparingDouble(RuleSnippet::score).reversed())
                .limit(MAX_RULE_SNIPPETS_PER_COMPETITION)
                .collect(Collectors.toList());

        double score = topSnippets.stream().mapToDouble(RuleSnippet::score).sum();
        score += scoreMetadata(competition.getTitle(), keywords) * 1.5;
        score += scoreMetadata(competition.getType(), keywords);
        score += scoreMetadata(competition.getHostUnit(), keywords) * 0.8;
        if (prioritizeCurrentCompetition) {
            score += 4.0;
        }

        return new CompetitionRuleMatch(competition, score, topSnippets);
    }

    private void collectSnippets(String sourceText,
                                 String section,
                                 String question,
                                 List<String> keywords,
                                 double fieldBoost,
                                 List<RuleSnippet> collector) {
        for (String segment : splitRuleSegments(sourceText)) {
            double score = scoreText(segment, question, keywords) * fieldBoost;
            if (score <= 0) {
                continue;
            }
            collector.add(new RuleSnippet(section, segment, score));
        }
    }

    private List<String> splitRuleSegments(String text) {
        if (text == null || text.isBlank()) {
            return Collections.emptyList();
        }
        List<String> segments = new ArrayList<>();
        String normalized = text.replace("\r", "\n").replace('\u00A0', ' ').trim();
        for (String paragraph : normalized.split("\\n+")) {
            String compact = paragraph.trim().replaceAll("\\s+", " ");
            if (compact.isBlank()) {
                continue;
            }
            if (compact.length() <= MAX_RULE_SNIPPET_LENGTH) {
                segments.add(compact);
                continue;
            }
            StringBuilder current = new StringBuilder();
            for (String sentence : compact.split("(?<=[。；;！？!?])")) {
                String trimmed = sentence.trim();
                if (trimmed.isBlank()) {
                    continue;
                }
                if (current.length() + trimmed.length() + 1 > MAX_RULE_SNIPPET_LENGTH && current.length() > 0) {
                    segments.add(current.toString().trim());
                    current.setLength(0);
                }
                if (trimmed.length() > MAX_RULE_SNIPPET_LENGTH) {
                    for (int start = 0; start < trimmed.length(); start += MAX_RULE_SNIPPET_LENGTH) {
                        int end = Math.min(trimmed.length(), start + MAX_RULE_SNIPPET_LENGTH);
                        segments.add(trimmed.substring(start, end));
                    }
                    continue;
                }
                if (current.length() > 0) {
                    current.append(' ');
                }
                current.append(trimmed);
            }
            if (current.length() > 0) {
                segments.add(current.toString().trim());
            }
        }
        return segments;
    }

    private double scoreText(String text, String question, List<String> keywords) {
        String normalizedText = normalizeSearchText(text);
        if (normalizedText.isBlank()) {
            return 0;
        }

        double score = 0;
        String normalizedQuestion = normalizeSearchText(question);
        if (!normalizedQuestion.isBlank() && normalizedQuestion.length() <= 18 && normalizedText.contains(normalizedQuestion)) {
            score += 6;
        }

        int matchedKeywordCount = 0;
        for (String keyword : keywords) {
            String normalizedKeyword = normalizeSearchText(keyword);
            if (normalizedKeyword.isBlank()) {
                continue;
            }
            int occurrences = countOccurrences(normalizedText, normalizedKeyword);
            if (occurrences <= 0) {
                continue;
            }
            matchedKeywordCount++;
            score += keywordWeight(keyword) * Math.min(occurrences, 3);
        }

        if (matchedKeywordCount >= 2) {
            score += 2;
        }
        return score;
    }

    private double scoreMetadata(String text, List<String> keywords) {
        String normalizedText = normalizeSearchText(text);
        if (normalizedText.isBlank()) {
            return 0;
        }
        double score = 0;
        for (String keyword : keywords) {
            String normalizedKeyword = normalizeSearchText(keyword);
            if (!normalizedKeyword.isBlank() && normalizedText.contains(normalizedKeyword)) {
                score += Math.max(1.0, keywordWeight(keyword) - 1.0);
            }
        }
        return score;
    }

    private int countOccurrences(String text, String keyword) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(keyword, index)) >= 0) {
            count++;
            index += keyword.length();
        }
        return count;
    }

    private double keywordWeight(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return 0;
        }
        if (keyword.matches("\\d+人(以上|以内|以下)?")) {
            return 4.5;
        }
        if (List.of("报名", "报名时间", "截止", "组队", "队伍", "人数", "成员", "作品", "提交", "上传", "材料",
                "附件", "评审", "评分", "奖项", "获奖", "资格", "参赛").contains(keyword)) {
            return 3.0;
        }
        if (List.of("要求", "条件").contains(keyword)) {
            return 1.5;
        }
        return 2.0;
    }

    private List<String> extractRuleKeywords(String question) {
        if (question == null || question.isBlank()) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> keywords = new LinkedHashSet<>();
        String normalized = question.trim();

        Matcher titleMatcher = TITLE_PATTERN.matcher(normalized);
        while (titleMatcher.find()) {
            keywords.add(titleMatcher.group(1).trim());
        }

        Matcher peopleMatcher = PEOPLE_COUNT_PATTERN.matcher(normalized);
        while (peopleMatcher.find()) {
            keywords.add(peopleMatcher.group(1) + "人");
        }

        addKeywordsIfContains(normalized, keywords, List.of("报名"), List.of("报名", "报名时间", "截止"));
        addKeywordsIfContains(normalized, keywords, List.of("截止", "截止前"), List.of("截止", "报名截止"));
        addKeywordsIfContains(normalized, keywords, List.of("组队", "队伍", "人数", "几人", "成员"), List.of("组队", "队伍", "人数", "成员", "参赛"));
        addKeywordsIfContains(normalized, keywords, List.of("参赛", "参加"), List.of("参赛", "资格"));
        addKeywordsIfContains(normalized, keywords, List.of("作品", "提交", "上传", "材料", "附件"), List.of("作品", "提交", "上传", "材料", "附件"));
        addKeywordsIfContains(normalized, keywords, List.of("评审", "评分", "打分"), List.of("评审", "评分"));
        addKeywordsIfContains(normalized, keywords, List.of("奖项", "获奖", "证书"), List.of("奖项", "获奖"));
        addKeywordsIfContains(normalized, keywords, List.of("资格", "条件", "要求"), List.of("资格", "条件", "要求"));

        return new ArrayList<>(keywords);
    }

    private void addKeywordsIfContains(String text, Set<String> collector, List<String> hints, List<String> keywords) {
        if (hints.stream().anyMatch(text::contains)) {
            collector.addAll(keywords);
        }
    }

    private String normalizeSearchText(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\p{Punct}，。；：！？、“”‘’（）()【】《》]+", "");
    }

    private String formatRuleContext(List<CompetitionRuleMatch> ruleMatches) {
        return ruleMatches.stream()
                .map(match -> "竞赛：" + match.competition().getTitle() + "\n"
                        + match.snippets().stream()
                        .map(snippet -> "- [" + snippet.section() + "] " + snippet.text())
                        .collect(Collectors.joining("\n")))
                .collect(Collectors.joining("\n\n"));
    }

    private List<AiReferenceDto> buildRuleReferences(Competition competition, List<CompetitionRuleMatch> ruleMatches) {
        LinkedHashMap<String, AiReferenceDto> references = new LinkedHashMap<>();
        if (ruleMatches.isEmpty()) {
            if (competition != null) {
                references.put(String.valueOf(competition.getId()), new AiReferenceDto(
                        "COMPETITION",
                        String.valueOf(competition.getId()),
                        competition.getTitle(),
                        "当前未检索到足够的规则片段，请查看完整竞赛详情。",
                        "/competition/" + competition.getId()
                ));
            }
            return new ArrayList<>(references.values());
        }

        for (CompetitionRuleMatch ruleMatch : ruleMatches) {
            Competition matchedCompetition = ruleMatch.competition();
            String description = ruleMatch.snippets().stream()
                    .map(RuleSnippet::text)
                    .findFirst()
                    .map(this::trimReferenceDescription)
                    .orElse("命中了相关规则片段");
            references.put(String.valueOf(matchedCompetition.getId()), new AiReferenceDto(
                    "COMPETITION",
                    String.valueOf(matchedCompetition.getId()),
                    matchedCompetition.getTitle(),
                    description,
                    "/competition/" + matchedCompetition.getId()
            ));
        }
        return new ArrayList<>(references.values());
    }

    private String trimReferenceDescription(String text) {
        if (text == null || text.isBlank()) {
            return "命中了相关规则片段";
        }
        String compact = text.trim().replaceAll("\\s+", " ");
        if (compact.length() <= 96) {
            return compact;
        }
        return compact.substring(0, 93) + "...";
    }

    private List<AiReferenceDto> buildCompetitionReferences(Competition competition,
                                                            List<CompetitionResponse> recommendedCompetitions) {
        List<AiReferenceDto> references = new ArrayList<>();
        if (competition != null) {
            references.add(new AiReferenceDto(
                    "COMPETITION",
                    String.valueOf(competition.getId()),
                    competition.getTitle(),
                    "状态：" + competition.getStatus() + "，报名截止：" + competition.getRegEndTime(),
                    "/competition/" + competition.getId()
            ));
        }
        recommendedCompetitions.stream().limit(3).forEach(item -> references.add(new AiReferenceDto(
                "COMPETITION",
                String.valueOf(item.getId()),
                item.getTitle(),
                item.getMatchReason(),
                "/competition/" + item.getId()
        )));
        return references;
    }

    private List<AiReferenceDto> buildSkillReferences(UserProfile profile, List<CompetitionResponse> recommendedCompetitions) {
        List<AiReferenceDto> references = new ArrayList<>();
        profile.getUserExpertTags().stream()
                .sorted(Comparator.comparingInt(UserExpertTag::getXp).reversed())
                .limit(4)
                .forEach(tag -> references.add(new AiReferenceDto(
                        "SKILL",
                        String.valueOf(tag.getExpertTag().getId()),
                        tag.getExpertTag().getName(),
                        "经验值：" + tag.getXp() + "，等级：" + tag.getLevel(),
                        null
                )));
        recommendedCompetitions.stream().limit(3).forEach(item -> references.add(new AiReferenceDto(
                "COMPETITION",
                String.valueOf(item.getId()),
                item.getTitle(),
                item.getMatchReason(),
                "/competition/" + item.getId()
        )));
        return references;
    }

    private List<AiReferenceDto> buildTeamReferences(Team team, TeamSuggestionResponse response) {
        List<AiReferenceDto> references = new ArrayList<>();
        references.add(new AiReferenceDto(
                "TEAM",
                String.valueOf(team.getId()),
                team.getName(),
                "队伍状态：" + team.getStatus() + "，所属竞赛：" + team.getCompetition().getTitle(),
                "/team/manage?teamId=" + team.getId()
        ));
        if (response.getRecruitmentId() != null) {
            references.add(new AiReferenceDto(
                    "RECRUITMENT",
                    String.valueOf(response.getRecruitmentId()),
                    "当前招募需求",
                    "缺口技能：" + String.join("、", response.getMissingSkills()),
                    "/team/manage?teamId=" + team.getId()
            ));
        }
        response.getRecommendations().stream().limit(3).forEach(item -> references.add(new AiReferenceDto(
                "USER",
                item.getUser().getUid(),
                item.getUser().getNickname(),
                String.join("；", item.getMatchReasons()),
                "/user/profile/" + item.getUser().getUid()
        )));
        return references;
    }

    private List<String> buildConsultSuggestions(Competition competition, List<CompetitionResponse> recommendedCompetitions) {
        List<String> suggestions = new ArrayList<>();
        if (competition != null) {
            suggestions.add("查看该竞赛详情页，确认报名时间和队伍人数限制");
        }
        if (!recommendedCompetitions.isEmpty()) {
            suggestions.add("优先关注匹配度最高的 2-3 个竞赛");
        }
        suggestions.add("完善个人技能标签，可提升后续推荐准确度");
        return suggestions;
    }

    private List<String> buildRuleConsultSuggestions(Competition competition, List<CompetitionRuleMatch> ruleMatches) {
        List<String> suggestions = new ArrayList<>();
        if (competition != null) {
            suggestions.add("打开该竞赛详情页，逐条核对完整规则和时间节点");
        }
        if (ruleMatches.isEmpty()) {
            suggestions.add("在问题中补充竞赛名称或更具体的规则条件");
            suggestions.add("改问报名、人数、材料、评审等更明确的问题");
            return suggestions;
        }
        if (ruleMatches.size() > 1) {
            suggestions.add("分别打开命中的竞赛详情页，核对规则差异");
        }
        suggestions.add("优先确认报名截止时间、队伍人数和提交材料要求");
        return suggestions;
    }

    private Team resolveTeamContext(String userId, Long teamId) {
        if (teamId != null) {
            return teamRepository.findById(teamId).orElseThrow(() -> new RuntimeException("队伍不存在"));
        }
        List<TeamMember> memberships = teamMemberRepository.findByUserUid(userId);
        if (memberships.isEmpty()) {
            throw new RuntimeException("当前用户暂无可分析的队伍");
        }
        if (memberships.size() > 1) {
            throw new MultiTeamException(memberships);
        }
        return memberships.get(0).getTeam();
    }

    private void ensureTeamAccessible(String userId, Team team) {
        boolean isCaptain = team.getCaptain() != null && userId.equals(team.getCaptain().getUid());
        boolean isMember = teamMemberRepository.findByTeamIdAndUserUid(team.getId(), userId).isPresent();
        if (!isCaptain && !isMember) {
            throw new RuntimeException("无权访问该队伍的 AI 建议");
        }
    }

    private String buildTeamSummary(Team team) {
        List<String> memberNames = teamMemberRepository.findByTeamId(team.getId()).stream()
                .map(item -> item.getUser().getNickname())
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        return "队伍 " + team.getName() + "，竞赛 " + team.getCompetition().getTitle() + "，当前成员："
                + String.join("、", memberNames);
    }

    private void initializeChatResponse(AiChatResponse response, AiAssistantMode mode) {
        response.setMode(mode);
        response.setAssistantUid(SystemAssistantInitializer.ASSISTANT_UID);
        response.setResponseSource(AiResponseSource.FALLBACK);
    }

    private void initializeResponse(SkillAnalysisResponse response) {
        response.setAssistantUid(SystemAssistantInitializer.ASSISTANT_UID);
        response.setResponseSource(AiResponseSource.FALLBACK);
    }

    private void initializeResponse(TeamSuggestionResponse response) {
        response.setAssistantUid(SystemAssistantInitializer.ASSISTANT_UID);
        response.setResponseSource(AiResponseSource.FALLBACK);
    }

    private String resolveReply(LlmClient.CompletionResult completion, String fallback) {
        if (completion.responseSource() == AiResponseSource.LLM && completion.content() != null && !completion.content().isBlank()) {
            return completion.content();
        }
        return fallback;
    }

    private void applyCompletion(AiChatResponse response, LlmClient.CompletionResult completion) {
        applySharedMetadata(response, completion.responseSource(), completion.degraded(), completion.warning());
        response.setModelName(completion.modelName());
    }

    private void applyCompletion(SkillAnalysisResponse response, LlmClient.CompletionResult completion) {
        response.setResponseSource(completion.responseSource());
        response.setDegraded(completion.degraded());
        response.setWarning(completion.warning());
    }

    private void applyCompletion(TeamSuggestionResponse response, LlmClient.CompletionResult completion) {
        response.setResponseSource(completion.responseSource());
        response.setDegraded(completion.degraded());
        response.setWarning(completion.warning());
    }

    private void applySharedMetadata(AiChatResponse response, AiResponseSource source, boolean degraded, String warning) {
        response.setResponseSource(source);
        response.setDegraded(degraded);
        response.setWarning(warning);
    }

    private void recordResponseMetrics(String endpoint, AiAssistantMode mode, AiResponseSource source, boolean degraded) {
        meterRegistry.counter(
                "scms.ai.responses",
                "endpoint", endpoint,
                "mode", mode.name(),
                "source", source.name()
        ).increment();
        if (degraded) {
            meterRegistry.counter(
                    "scms.ai.responses.degraded",
                    "endpoint", endpoint,
                    "mode", mode.name()
            ).increment();
        }
    }

    private record CompetitionRuleMatch(Competition competition, double score, List<RuleSnippet> snippets) {
    }

    private record RuleSnippet(String section, String text, double score) {
    }

    private static class MultiTeamException extends RuntimeException {
        private final List<TeamMember> memberships;

        MultiTeamException(List<TeamMember> memberships) {
            super("用户参与多个队伍，请指定要咨询的队伍");
            this.memberships = memberships;
        }

        List<TeamMember> getMemberships() {
            return memberships;
        }
    }
}
