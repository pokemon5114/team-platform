package com.competition.team.dto.response;

import java.util.List;

/**
 * 项目风险视图。
 *
 * @param level   LOW / MEDIUM / HIGH
 * @param score   风险分(0-100,越高越紧急)
 * @param reasons 中文风险原因列表
 */
public record ProjectRiskView(String level, int score, List<String> reasons) {

    public static ProjectRiskView low() {
        return new ProjectRiskView("LOW", 0, List.of());
    }
}
