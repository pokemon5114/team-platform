package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 团队稳定匹配结果(Gale-Shapley) */
@Data
public class StableMatchView {
    private Long teamId;
    private LocalDateTime runTime;
    private int candidateCount;
    private int matchedCount;
    private List<Pair> pairs = new ArrayList<>();

    @Data
    public static class Pair {
        private Long userId;
        private String realName;
        private String college;
        private Long recruitmentId;
        private String positionName;
        private double matchScore;
        private Double assessmentScore;
        private boolean hasAssessment;
        private double score;
    }
}
