package com.competition.team.service.impl;

import com.competition.team.dto.response.AiUsageView;
import com.competition.team.service.interfaces.AiUsageService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 用量统计:直接聚合 ai_chat_message。
 * 历史数据没有耗时/Token/状态字段时,按 mode 回退推断,保证新旧数据都能统计。
 */
@Service
@RequiredArgsConstructor
public class AiUsageServiceImpl implements AiUsageService {

    private static final int TREND_DAYS = 30;
    private static final int TOP_USER_LIMIT = 10;

    private final JdbcTemplate jdbc;

    @Override
    public AiUsageView usage() {
        Map<String, Object> summary = jdbc.queryForMap(
                "SELECT COUNT(*) AS total, " +
                        "SUM(CASE WHEN status = 'SUCCESS' OR (status IS NULL AND mode = 'LLM') THEN 1 ELSE 0 END) AS success, " +
                        "SUM(CASE WHEN status = 'FALLBACK' THEN 1 ELSE 0 END) AS fallback, " +
                        "SUM(CASE WHEN status = 'LOCAL' OR (status IS NULL AND mode = 'LOCAL') THEN 1 ELSE 0 END) AS local, " +
                        "COALESCE(SUM(token_count), 0) AS tokens, " +
                        "COALESCE(AVG(latency_ms), 0) AS latency " +
                        "FROM ai_chat_message WHERE role = 'ASSISTANT'");
        long totalAnswers = longValue(value(summary, "total"));
        long success = longValue(value(summary, "success"));
        long fallback = longValue(value(summary, "fallback"));
        long local = longValue(value(summary, "local"));
        long totalTokens = longValue(value(summary, "tokens"));
        double avgLatency = doubleValue(value(summary, "latency"));
        long llmAttempts = success + fallback;
        double successRate = llmAttempts == 0 ? 0 : round(success * 100.0 / llmAttempts, 1);

        long totalQuestions = countLong("SELECT COUNT(*) FROM ai_chat_message WHERE role = 'USER'");
        long activeUsers = countLong("SELECT COUNT(DISTINCT user_id) FROM ai_chat_message WHERE role = 'USER'");
        long todayQuestions = queryLong("SELECT COUNT(*) FROM ai_chat_message WHERE role = 'USER' " +
                "AND create_time >= ?", LocalDate.now().atStartOfDay());

        return new AiUsageView(totalQuestions, totalAnswers, success, fallback, local, successRate,
                totalTokens, round(avgLatency, 1), activeUsers, todayQuestions, trend(), topUsers());
    }

    /** 近 30 天按天统计,缺失日期补 0 */
    private List<AiUsageView.AiUsageTrendPoint> trend() {
        LocalDate from = LocalDate.now().minusDays(TREND_DAYS - 1L);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT DATE(create_time) AS `day`, " +
                        "SUM(CASE WHEN role = 'USER' THEN 1 ELSE 0 END) AS questions, " +
                        "SUM(CASE WHEN role = 'ASSISTANT' THEN 1 ELSE 0 END) AS answers, " +
                        "COALESCE(SUM(CASE WHEN role = 'ASSISTANT' THEN token_count ELSE 0 END), 0) AS tokens, " +
                        "COALESCE(AVG(CASE WHEN role = 'ASSISTANT' THEN latency_ms END), 0) AS latency " +
                        "FROM ai_chat_message WHERE create_time >= ? " +
                        "GROUP BY DATE(create_time) ORDER BY `day`", from.atStartOfDay());
        Map<String, Map<String, Object>> byDate = new HashMap<>();
        for (Map<String, Object> row : rows) {
            byDate.put(dateKey(value(row, "day")), row);
        }
        List<AiUsageView.AiUsageTrendPoint> points = new ArrayList<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            String date = from.plusDays(i).toString();
            Map<String, Object> row = byDate.get(date);
            if (row == null) {
                points.add(new AiUsageView.AiUsageTrendPoint(date, 0, 0, 0, 0));
            } else {
                points.add(new AiUsageView.AiUsageTrendPoint(date,
                        longValue(value(row, "questions")), longValue(value(row, "answers")),
                        longValue(value(row, "tokens")), round(doubleValue(value(row, "latency")), 1)));
            }
        }
        return points;
    }

    private List<AiUsageView.AiUsageUserRow> topUsers() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT u.real_name AS user_name, " +
                        "SUM(CASE WHEN m.role = 'USER' THEN 1 ELSE 0 END) AS questions, " +
                        "SUM(CASE WHEN m.role = 'ASSISTANT' THEN 1 ELSE 0 END) AS answers, " +
                        "COALESCE(SUM(CASE WHEN m.role = 'ASSISTANT' THEN m.token_count ELSE 0 END), 0) AS tokens " +
                        "FROM ai_chat_message m LEFT JOIN `user` u ON u.id = m.user_id " +
                        "GROUP BY m.user_id, u.real_name ORDER BY questions DESC, answers DESC LIMIT " + TOP_USER_LIMIT);
        List<AiUsageView.AiUsageUserRow> users = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Object name = value(row, "user_name");
            users.add(new AiUsageView.AiUsageUserRow(name == null ? "未知用户" : String.valueOf(name),
                    longValue(value(row, "questions")), longValue(value(row, "answers")),
                    longValue(value(row, "tokens"))));
        }
        return users;
    }

    private long countLong(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    private long queryLong(String sql, Object arg) {
        Long value = jdbc.queryForObject(sql, Long.class, arg);
        return value == null ? 0 : value;
    }

    private String dateKey(Object value) {
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        String text = String.valueOf(value);
        return text.length() >= 10 ? text.substring(0, 10) : text;
    }

    /** 兼容不同驱动返回的列名大小写 */
    private Object value(Map<String, Object> row, String key) {
        if (row.containsKey(key)) {
            return row.get(key);
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private double doubleValue(Object value) {
        return value instanceof Number number ? number.doubleValue() : 0d;
    }

    private double round(double value, int scale) {
        double factor = Math.pow(10, scale);
        return Math.round(value * factor) / factor;
    }
}
