package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.repository.RateLimitCounterRepository;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI 提问限流:按用户做每分钟与每日双窗口计数,限制可在「规则配置」中调整。
 * 计数落库(rate_limit_counter),多实例共享;数据库不可用时自动降级为单机内存计数。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiRateLimiter {

    private static final long MINUTE_MILLIS = 60_000L;
    private static final String KEY_PREFIX = "ai:user:";

    private final SystemConfigService systemConfigService;
    private final RateLimitCounterRepository counterRepository;
    // 内存兜底:数据库异常时仍能限制单实例
    private final Map<Long, Deque<Long>> minuteHits = new ConcurrentHashMap<>();
    private final Map<Long, DayCounter> dayHits = new ConcurrentHashMap<>();

    /** 校验并记录一次提问,超限时抛出 429 业务异常 */
    public void check(Long userId) {
        int perMinute = Math.max(0, systemConfigService.getInt("ai.rate.limit.per.minute"));
        int perDay = Math.max(0, systemConfigService.getInt("ai.rate.limit.per.day"));
        if (perMinute <= 0 && perDay <= 0) {
            return;
        }
        try {
            LocalDateTime minuteWindow = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
            LocalDateTime dayWindow = LocalDate.now().atStartOfDay();
            checkWindow(KEY_PREFIX + userId + ":minute", minuteWindow, perMinute,
                    "提问过于频繁，请稍后再试（每分钟最多 " + perMinute + " 次）");
            checkWindow(KEY_PREFIX + userId + ":day", dayWindow, perDay,
                    "今日 AI 提问次数已达上限（" + perDay + " 次），请明天再试");
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("限流计数写入数据库失败,已降级为内存计数: {}", e.getMessage());
            checkMemory(userId, perMinute, perDay);
        }
    }

    /** 窗口计数 +1 后判断是否超限;limit<=0 表示不限制该窗口 */
    private void checkWindow(String key, LocalDateTime windowStart, int limit, String message) {
        if (limit <= 0) {
            return;
        }
        int updated = counterRepository.increment(key, windowStart);
        if (updated == 0) {
            try {
                counterRepository.insert(key, windowStart);
            } catch (DuplicateKeyException e) {
                // 其他实例刚插入同一窗口,补一次累加
                counterRepository.increment(key, windowStart);
            }
        }
        Integer count = counterRepository.findCounter(key, windowStart);
        if (count != null && count > limit) {
            throw BusinessException.of(ErrorCode.TOO_MANY_REQUESTS, message);
        }
    }

    /** 数据库不可用时的单机内存计数,行为与旧实现一致 */
    private void checkMemory(Long userId, int perMinute, int perDay) {
        long now = System.currentTimeMillis();
        LocalDate today = LocalDate.now();
        synchronized (this) {
            Deque<Long> hits = minuteHits.computeIfAbsent(userId, key -> new ArrayDeque<>());
            while (!hits.isEmpty() && now - hits.peekFirst() >= MINUTE_MILLIS) {
                hits.pollFirst();
            }
            if (perMinute > 0 && hits.size() >= perMinute) {
                throw BusinessException.of(ErrorCode.TOO_MANY_REQUESTS,
                        "提问过于频繁，请稍后再试（每分钟最多 " + perMinute + " 次）");
            }
            DayCounter counter = dayHits.computeIfAbsent(userId, key -> new DayCounter(today));
            if (!today.equals(counter.date)) {
                counter.date = today;
                counter.count = 0;
            }
            if (perDay > 0 && counter.count >= perDay) {
                throw BusinessException.of(ErrorCode.TOO_MANY_REQUESTS,
                        "今日 AI 提问次数已达上限（" + perDay + " 次），请明天再试");
            }
            hits.addLast(now);
            counter.count++;
        }
    }

    /** 每日凌晨清理两天前的窗口计数,避免表无限增长 */
    @Scheduled(cron = "0 40 3 * * ?")
    public void cleanupExpired() {
        try {
            int removed = counterRepository.deleteBefore(LocalDateTime.now().minusDays(2));
            if (removed > 0) {
                log.info("限流计数清理: 删除 {} 条过期窗口记录", removed);
            }
        } catch (Exception e) {
            log.warn("限流计数清理失败: {}", e.getMessage());
        }
    }

    private static final class DayCounter {
        private LocalDate date;
        private int count;

        private DayCounter(LocalDate date) {
            this.date = date;
        }
    }
}
