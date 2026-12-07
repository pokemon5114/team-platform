package com.competition.team.service.interfaces;

import com.competition.team.dto.response.CandidateResponse;
import com.competition.team.dto.response.RecommendationResponse;
import com.competition.team.matching.ApplicantScore;

import java.util.List;

/**
 * 匹配推荐服务
 */
public interface MatchingService {

    /** 学生侧:推荐适合加入的团队岗位 */
    List<RecommendationResponse> recommendForUser(Long userId);

    /** 负责人侧:为团队/招募岗位推荐候选人 */
    List<CandidateResponse> recommendCandidates(Long leaderId, Long teamId, Long recruitmentId);

    /** 计算某申请人与指定招募岗位的匹配度(0~100),用于负责人审核申请 */
    double scoreApplicant(Long applicantId, Long recruitmentId);

    /** 匹配度 + 能力测评分 → 综合分(0.6*匹配 + 0.4*测评) */
    ApplicantScore evaluateApplicant(Long userId, Long recruitmentId);
}
