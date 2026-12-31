package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.util.PageUtils;
import com.competition.team.entity.Notification;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.repository.NotificationRepository;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.ws.NotificationSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationSocketHandler notificationSocketHandler;

    @Override
    public void send(Long userId, NotificationType type, String title, String content) {
        try {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setType(type);
            notification.setTitle(title);
            notification.setContent(content);
            notificationRepository.insert(notification);
            // 实时推送到在线端
            notificationSocketHandler.pushToUser(userId, Map.of(
                    "event", "NOTIFICATION",
                    "data", notification));
        } catch (Exception e) {
            // 通知发送失败不影响主流程
            log.warn("通知发送失败: userId={}, title={}, error={}", userId, title, e.getMessage());
        }
    }

    @Override
    public PageResult<Notification> myNotifications(Long userId, Integer pageNum, Integer pageSize) {
        return myNotifications(userId, pageNum, pageSize, false);
    }

    @Override
    public PageResult<Notification> myNotifications(Long userId, Integer pageNum, Integer pageSize,
                                                    boolean unreadOnly) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = notificationRepository.countByUserId(userId, unreadOnly);
        List<Notification> list = notificationRepository.pageByUserId(userId, unreadOnly,
                PageUtils.offset(num, size), size);
        return PageResult.of(total, num, size, list);
    }

    @Override
    public int unreadCount(Long userId) {
        return notificationRepository.countUnread(userId);
    }

    @Override
    public void markRead(Long userId, Long notificationId) {
        notificationRepository.markRead(notificationId, userId);
    }

    @Override
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
    }
}
