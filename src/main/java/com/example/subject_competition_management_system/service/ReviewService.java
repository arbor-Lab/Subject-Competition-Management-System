package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.dto.review.ReviewResponse;
import com.example.subject_competition_management_system.dto.review.ReviewSubmitRequest;
import com.example.subject_competition_management_system.entity.*;
import com.example.subject_competition_management_system.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.HashMap;
import java.util.stream.Collectors;
import com.example.subject_competition_management_system.config.ReviewRobotInitializer;
import com.example.subject_competition_management_system.utils.MathUtils;
import com.example.subject_competition_management_system.utils.UserNameUtils;

@Service
public class ReviewService {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewDetailRepository reviewDetailRepository;

    @Autowired
    private WorkRepository workRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;
    
    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private ChatGroupRepository chatGroupRepository;

    @Autowired
    private ReviewTemplateRepository reviewTemplateRepository;

    @Autowired
    private CompetitionRepository competitionRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public void submitReview(ReviewSubmitRequest request, String judgeId) {
        if (request.getWorkId() == null) {
            throw new RuntimeException("作品ID不能为空");
        }
        Work work = workRepository.findById(Objects.requireNonNull(request.getWorkId()))
                .orElseThrow(() -> new RuntimeException("作品不存在"));

        User judge = userRepository.findByUid(judgeId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (reviewRepository.existsByWorkIdAndJudgeUid(request.getWorkId(), judgeId)) {
            throw new RuntimeException("您已对该作品进行过评分，不允许重复评审。");
        }

        boolean isAdmin = judge.getRoles().stream()
                .anyMatch(role -> role.getRoleCode().equals("ROLE_ADMIN"));

        if (!isAdmin) {
            Long competitionId = work.getTeam().getCompetition().getId();
            List<TeamMember> userMemberships = teamMemberRepository.findByUserUid(judgeId);
            boolean isParticipantInCompetition = userMemberships.stream()
                    .anyMatch(tm -> tm.getTeam().getCompetition().getId().equals(competitionId));
            
            if (isParticipantInCompetition) {
                throw new RuntimeException("利益冲突：您作为参赛选手或带队老师参与了本场竞赛，不能参与评审。");
            }
        }

        Review review = new Review();
        review.setWork(work);
        review.setJudge(judge);
        review.setComment(request.getComment());
        review.setRound(1);

        double totalScore = 0;
        Long compId = work.getTeam() != null && work.getTeam().getCompetition() != null ? work.getTeam().getCompetition().getId() : null;
        ReviewTemplate template = compId != null ? reviewTemplateRepository.findByCompetitionId(compId).orElse(null) : null;
        
        if (template != null && template.getCriteria() != null && !template.getCriteria().isEmpty() && request.getScores() != null) {
            double weightedSum = 0;
            double totalWeight = 0;
            for (ReviewTemplateCriteria criterion : template.getCriteria()) {
                Double score = request.getScores().get(criterion.getName());
                if (score != null) {
                    double weight = criterion.getWeight();
                    if (weight > 1.0) weight = weight / 100.0;
                    weightedSum += score * weight;
                    totalWeight += weight;
                }
            }
            if (totalWeight > 0) {
                totalScore = Math.min(MathUtils.roundToOneDecimal(weightedSum / totalWeight), 100.0);
            } else if (request.getScores().containsKey("default")) {
                totalScore = Math.min(MathUtils.roundToOneDecimal(request.getScores().get("default")), 100.0);
            } else {
                totalScore = Math.min(MathUtils.roundToOneDecimal(weightedSum), 100.0);
            }
        } else if (request.getScores() != null) {
            Competition competition = work.getTeam().getCompetition();
            if (competition.getScoringItems() != null && !competition.getScoringItems().isEmpty()) {
                double weightedSum = 0;
                double totalWeight = 0;
                for (CompetitionScoringItem item : competition.getScoringItems()) {
                    Double score = request.getScores().get(item.getName());
                    if (score != null) {
                        double weight = item.getWeight();
                        if (weight > 1.0) weight = weight / 100.0;
                        weightedSum += score * weight;
                        totalWeight += weight;
                    }
                }
                if (totalWeight > 0) {
                    totalScore = Math.min(MathUtils.roundToOneDecimal(weightedSum / totalWeight), 100.0);
                } else if (request.getScores().containsKey("default")) {
                    totalScore = Math.min(MathUtils.roundToOneDecimal(request.getScores().get("default")), 100.0);
                } else {
                    totalScore = Math.min(MathUtils.roundToOneDecimal(weightedSum), 100.0);
                }
            } else {
                if (request.getScores().containsKey("default")) {
                    totalScore = request.getScores().get("default");
                } else {
                    for (Double s : request.getScores().values()) {
                        totalScore += (s != null ? s : 0.0);
                    }
                }
                totalScore = Math.min(MathUtils.roundToOneDecimal(totalScore), 100.0);
            }
        }
        
        review.setScore(totalScore);
        review = reviewRepository.saveAndFlush(review);

        if (request.getScores() != null) {
            for (Map.Entry<String, Double> entry : request.getScores().entrySet()) {
                ReviewDetail detail = new ReviewDetail();
                detail.setReview(review);
                detail.setItemKey(entry.getKey());
                detail.setItemScore(MathUtils.roundToOneDecimal(entry.getValue()));
                reviewDetailRepository.save(detail);
            }
        }

        if (request.getValues() != null) {
            for (Map.Entry<String, String> entry : request.getValues().entrySet()) {
                ReviewDetail detail = new ReviewDetail();
                detail.setReview(review);
                detail.setItemKey(entry.getKey());
                detail.setItemValue(entry.getValue());
                reviewDetailRepository.save(detail);
            }
        }
        
        List<Review> allReviews = reviewRepository.findByWorkId(work.getId());
        double avgScore = allReviews.stream()
                .mapToDouble(Review::getScore)
                .average()
                .orElse(totalScore);
        
        work.setStatus("REVIEWED");
        work.setScore(MathUtils.roundToOneDecimal(avgScore));
        workRepository.saveAndFlush(work);
        
        notificationService.sendNotification(
            work.getTeam().getCaptain().getUid(),
            "REVIEW",
            "作品评审",
            "您的作品收到了新的评审。得分: " + MathUtils.roundToOneDecimal(totalScore)
        );

        chatGroupRepository.findByTeamId(work.getTeam().getId()).ifPresent(group -> {
            String content = "📊 系统通知：作品《" + work.getTitle() + "》收到了新的评审，平均分已更新为: " + String.format("%.1f", work.getScore()) + "。";
            chatService.sendSystemMessage(group.getId(), content);
        });
    }

    @Transactional
    public void autoScoreRemainingWorks(Competition competition) {
        if (competition.getReviewEndTime() != null && competition.getReviewEndTime().isAfter(java.time.LocalDateTime.now())) {
            return;
        }
        performRobotReview(competition, true);
    }

    @Transactional
    public void robotOneClickReview(Long competitionId, String robotUid) {
        if (!ReviewRobotInitializer.ROBOT_UID.equals(robotUid)) {
            throw new RuntimeException("权限不足：仅评审机器人账号可执行此操作");
        }
        Competition competition = competitionRepository.findById(Objects.requireNonNull(competitionId))
                .orElseThrow(() -> new RuntimeException("竞赛不存在"));
        if (!Competition.STATUS_REVIEWING.equals(competition.getStatus())) {
            throw new RuntimeException("操作无效：机器人仅能对处于‘评审中’状态的比赛进行一键评审");
        }
        performRobotReview(competition, false);
    }

    private void performRobotReview(Competition competition, boolean onlyIfNoReviews) {
        User robot = userRepository.findByUid(ReviewRobotInitializer.ROBOT_UID)
                .orElseThrow(() -> new RuntimeException("Robot user not found"));
        List<Work> works = workRepository.findByTeamCompetitionId(competition.getId());
        ReviewTemplate template = reviewTemplateRepository.findByCompetitionId(competition.getId()).orElse(null);
        Random random = new Random();

        for (Work work : works) {
            List<Review> reviews = reviewRepository.findByWorkId(work.getId());
            boolean alreadyReviewedByRobot = reviews.stream()
                    .anyMatch(r -> r.getJudge().getUid().equals(robot.getUid()));
            if (alreadyReviewedByRobot) continue;
            if (onlyIfNoReviews && !reviews.isEmpty()) {
                if (work.getScore() == null) syncWorkScore(work, reviews);
                continue;
            }

            Review review = new Review();
            review.setWork(work);
            review.setJudge(robot);
            review.setComment("自动评分 (评审机器人)");
            review.setRound(1);

            double totalScore = 0;
            Map<String, Double> scoreMap = new HashMap<>();

            if (template != null && template.getCriteria() != null && !template.getCriteria().isEmpty()) {
                double weightedSum = 0;
                double totalWeight = 0;
                for (ReviewTemplateCriteria criterion : template.getCriteria()) {
                    double randomScore = MathUtils.roundToOneDecimal(72 + random.nextDouble() * 20);
                    scoreMap.put(criterion.getName(), randomScore);
                    double weight = criterion.getWeight();
                    if (weight > 1.0) weight = weight / 100.0;
                    weightedSum += randomScore * weight;
                    totalWeight += weight;
                }
                if (totalWeight > 0) totalScore = MathUtils.roundToOneDecimal(weightedSum / totalWeight);
                else totalScore = MathUtils.roundToOneDecimal(weightedSum);
            } else {
                totalScore = MathUtils.roundToOneDecimal(78 + random.nextDouble() * 12);
            }

            review.setScore(totalScore);
            review = reviewRepository.save(review);

            for (Map.Entry<String, Double> entry : scoreMap.entrySet()) {
                ReviewDetail detail = new ReviewDetail();
                detail.setReview(review);
                detail.setItemKey(entry.getKey());
                detail.setItemScore(MathUtils.roundToOneDecimal(entry.getValue()));
                reviewDetailRepository.save(detail);
            }
            List<Review> allReviews = reviewRepository.findByWorkId(work.getId());
            syncWorkScore(work, allReviews);
        }
    }

    private void syncWorkScore(Work work, List<Review> reviews) {
        if (reviews.isEmpty()) return;
        double avgScore = reviews.stream()
                .mapToDouble(Review::getScore)
                .average()
                .orElse(0.0);
        work.setScore(MathUtils.roundToOneDecimal(avgScore));
        work.setStatus("REVIEWED");
        workRepository.save(work);
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getPublicReviewsByWork(Long workId) {
        Work work = workRepository.findById(Objects.requireNonNull(workId))
                .orElseThrow(() -> new RuntimeException("作品不存在"));
        Competition comp = work.getTeam().getCompetition();
        boolean resultsVisible = "RESULT_ANNOUNCED".equals(comp.getStatus()) || "ENDED".equals(comp.getStatus());
        if (!resultsVisible) {
            if (comp.getConclusionTime() != null && comp.getConclusionTime().isBefore(java.time.LocalDateTime.now())) {
                resultsVisible = true;
            }
        }
        if (!resultsVisible) throw new RuntimeException("竞赛结果尚未公示，评审详情暂不公开。");
        List<Review> reviews = reviewRepository.findByWorkId(workId);
        return reviews.stream().map(this::convertToResponse).collect(Collectors.toList());
    }

    private ReviewResponse convertToResponse(Review review) {
        ReviewResponse response = new ReviewResponse();
        response.setId(review.getId());
        response.setJudgeNickname(UserNameUtils.resolveDisplayName(review.getJudge()));
        response.setScore(review.getScore());
        response.setComment(review.getComment());
        Map<String, Double> scores = new HashMap<>();
        Map<String, String> values = new HashMap<>();
        List<ReviewDetail> details = reviewDetailRepository.findByReviewId(review.getId());
        for (ReviewDetail detail : details) {
            if (detail.getItemScore() != null) scores.put(detail.getItemKey(), detail.getItemScore());
            if (detail.getItemValue() != null) values.put(detail.getItemKey(), detail.getItemValue());
        }
        response.setScores(scores);
        response.setValues(values);
        return response;
    }
}
