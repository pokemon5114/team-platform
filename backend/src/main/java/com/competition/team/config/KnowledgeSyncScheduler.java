package com.competition.team.config;

import com.competition.team.service.interfaces.KnowledgeService;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 知识库自动同步:按「规则配置」中的开关与 Cron 定时把竞赛、已通过成果同步到知识库。
 * 每分钟检查一次配置计算出的下次执行时间,因此修改 Cron 或开关后无需重启即可生效;
 * 应用启动时若距上次同步超过 20 小时会异步补跑一次。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeSyncScheduler {

    static final String KEY_ENABLED = "knowledge.sync.enabled";
    static final String KEY_CRON = "knowledge.sync.cron";
    static final String KEY_LAST_TIME = "knowledge.sync.last.time";
    static final String KEY_LAST_STATUS = "knowledge.sync.last.status";
    static final String KEY_LAST_RESULT = "knowledge.sync.last.result";

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** 启动补跑阈值:距上次成功同步超过该小时数才在启动时补跑 */
    private static final int STARTUP_STALE_HOURS = 20;

    private final KnowledgeService knowledgeService;
    private final SystemConfigService systemConfigService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** 应用就绪后按需补跑一次,避免重启后长时间没有同步数据 */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!enabled()) {
            return;
        }
        LocalDateTime last = lastSyncTime();
        if (last != null && last.plusHours(STARTUP_STALE_HOURS).isAfter(LocalDateTime.now())) {
            return;
        }
        CompletableFuture.runAsync(() -> runSync("启动补跑"));
    }

    /** 每分钟检查是否到达配置的下次执行时间 */
    @Scheduled(cron = "0 * * * * *")
    public void poll() {
        if (running.get() || !enabled()) {
            return;
        }
        LocalDateTime last = lastSyncTime();
        if (last == null) {
            return;
        }
        try {
            CronExpression expression = CronExpression.parse(systemConfigService.getString(KEY_CRON));
            LocalDateTime next = expression.next(last);
            if (next != null && !LocalDateTime.now().isBefore(next)) {
                runSync("定时同步");
            }
        } catch (IllegalArgumentException e) {
            log.warn("知识库同步 Cron 表达式无效,已跳过本次检查: {}", e.getMessage());
        }
    }

    private void runSync(String trigger) {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            var result = knowledgeService.syncPlatform();
            log.info("知识库{}完成: 竞赛 {} 篇、成果 {} 篇,当前 {} 篇文档 / {} 个片段", trigger,
                    result.competitionDocuments(), result.achievementDocuments(),
                    result.totalDocuments(), result.totalChunks());
        } catch (Exception e) {
            systemConfigService.setValue(KEY_LAST_TIME, LocalDateTime.now().format(TIME_FORMAT));
            systemConfigService.setValue(KEY_LAST_STATUS, "FAILED");
            systemConfigService.setValue(KEY_LAST_RESULT, "同步失败: " + e.getMessage());
            log.warn("知识库{}失败: {}", trigger, e.getMessage());
        } finally {
            running.set(false);
        }
    }

    private boolean enabled() {
        return "ON".equalsIgnoreCase(systemConfigService.getString(KEY_ENABLED));
    }

    private LocalDateTime lastSyncTime() {
        String value = systemConfigService.getString(KEY_LAST_TIME);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, TIME_FORMAT);
        } catch (Exception e) {
            return null;
        }
    }
}
