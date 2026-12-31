package com.competition.team.entity;

import com.competition.team.entity.enums.NotificationType;
import lombok.Data;

import java.time.LocalDateTime;

/** 通知消息 */
@Data
public class Notification {
    private Long id;
    private Long userId;
    private NotificationType type;
    private String title;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
}
