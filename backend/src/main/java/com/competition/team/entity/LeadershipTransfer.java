package com.competition.team.entity;

import com.competition.team.entity.enums.TransferStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 队长转让请求:需接任成员确认后才生效 */
@Data
public class LeadershipTransfer {
    private Long id;
    private Long teamId;
    private Long fromUserId;
    private Long toUserId;
    private TransferStatus status;
    private LocalDateTime createTime;
    private LocalDateTime handleTime;
}
