package com.competition.team.dto.response;

import lombok.Data;

/** 可发起交流的其他团队 */
@Data
public class TeamContactResponse {
    private Long id;
    private String name;
    private String leaderName;
    private String competitionName;
    private Integer memberCount;
    private String status;
}
