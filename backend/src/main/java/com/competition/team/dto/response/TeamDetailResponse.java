package com.competition.team.dto.response;

import java.util.List;

/** 团队详情响应:基本信息 + 成员 + 招募岗位 */
public record TeamDetailResponse(
        TeamView team,
        List<MemberView> members,
        List<RecruitmentResponse> recruitments) {
}
