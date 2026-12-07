package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.entity.Notification;
import com.competition.team.entity.enums.NotificationType;

/**
 * 通知服务
 */
public interface NotificationService {

    void send(Long userId, NotificationType type, String title, String content);

    PageResult<Notification> myNotifications(Long userId, Integer pageNum, Integer pageSize);

    /** 我的通知(分页,unreadOnly 为 true 时只看未读) */
    PageResult<Notification> myNotifications(Long userId, Integer pageNum, Integer pageSize, boolean unreadOnly);

    int unreadCount(Long userId);

    void markRead(Long userId, Long notificationId);

    void markAllRead(Long userId);
}
