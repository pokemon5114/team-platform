package com.competition.team.matching;

/**
 * 申请人综合评分
 *
 * @param match       人岗匹配度(四维加权,0-100)
 * @param assessment  能力测评分(0-100),未参加测评时为 null
 * @param hasAssessment 是否参加过该岗位的能力测评
 * @param composite   综合分 = 0.6 * 匹配度 + 0.4 * 测评分(未测评时测评部分记 0)
 */
public record ApplicantScore(
        double match,
        Double assessment,
        boolean hasAssessment,
        double composite) {
}
