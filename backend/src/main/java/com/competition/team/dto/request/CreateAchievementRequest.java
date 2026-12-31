package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** 新建成果请求 */
public record CreateAchievementRequest(
        @NotBlank(message = "成果名称不能为空") @Size(max = 200) String name,
        @Pattern(regexp = "DOCUMENT|CODE|DATA|AWARD|OTHER|TEMPLATE", message = "成果分类不合法") String category,
        @Size(max = 2000) String description,
        Long projectId,
        /** 关联竞赛(不填时默认取项目所属竞赛) */
        Long competitionId,
        /** 关联里程碑 */
        Long milestoneId,
        /** 获奖信息(分类为 AWARD 时填写) */
        @Size(max = 30) String awardLevel,
        @Size(max = 200) String awardName,
        @Size(max = 100) String certificateNo,
        LocalDate awardDate,
        /** 成果贡献人 */
        List<AchievementContributorRequest> contributors) {
}
