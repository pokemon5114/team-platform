package com.competition.team.dto.response;

import lombok.Data;

/** 单题作答记录(用于测评详情回看) */
@Data
public class AssessmentAnswerView {
    private Long questionId;
    private String chosen;
    private Boolean correct;
}
