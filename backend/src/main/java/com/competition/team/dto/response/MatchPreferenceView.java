package com.competition.team.dto.response;

import lombok.Data;

/** 学生志愿(展示用) */
@Data
public class MatchPreferenceView {
    private Long recruitmentId;
    private Integer rankNo;
    private String positionName;
    private String teamName;
    private String status;
}
