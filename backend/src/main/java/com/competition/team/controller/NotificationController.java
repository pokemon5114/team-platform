package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.entity.Notification;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 通知管理接口 */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthenticationFacade authenticationFacade;

    @GetMapping
    public Result<PageResult<Notification>> my(@RequestParam(required = false) Integer pageNum,
                                               @RequestParam(required = false) Integer pageSize,
                                               @RequestParam(required = false, defaultValue = "false") boolean unreadOnly) {
        return Result.success(
                notificationService.myNotifications(authenticationFacade.getCurrentUserId(), pageNum, pageSize, unreadOnly));
    }

    @GetMapping("/unread-count")
    public Result<Integer> unreadCount() {
        return Result.success(notificationService.unreadCount(authenticationFacade.getCurrentUserId()));
    }

    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        notificationService.markRead(authenticationFacade.getCurrentUserId(), id);
        return Result.success("已标记已读", null);
    }

    @PutMapping("/read-all")
    public Result<Void> markAllRead() {
        notificationService.markAllRead(authenticationFacade.getCurrentUserId());
        return Result.success("已全部标记已读", null);
    }
}
