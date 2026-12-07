package com.competition.team.dto.response;

import java.util.List;

/** 个性化推荐响应 */
public record RecommendationResponse(
        RecruitmentResponse recruitment,
        double score,
        List<String> matchedTags) {
}
