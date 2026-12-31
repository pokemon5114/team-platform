package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.response.SystemConfigItem;
import com.competition.team.entity.SystemConfig;
import com.competition.team.repository.SystemConfigRepository;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 业务规则配置:综合分权重、测评门槛、在队上限、申请冷却、候补规则等。
 * 配置值保存在 system_config 表,内存缓存一份供评分等高频路径读取。
 */
@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl implements SystemConfigService {

    /** 配置元数据定义 */
    private record Definition(String key, String label, String defaultValue,
                              String description, String type, List<String> options) {
    }

    private static final List<Definition> DEFINITIONS = List.of(
            new Definition("composite.weight.match", "综合分 · 匹配度权重", "0.6",
                    "综合分中「人岗匹配度」的权重,测评权重与它相加建议为 1", "NUMBER", null),
            new Definition("composite.weight.assessment", "综合分 · 测评分权重", "0.4",
                    "综合分中「岗位测评成绩」的权重", "NUMBER", null),
            // 匹配算法四维权重(报告 5.6),合计不必为 100,总分仍截断到 100
            new Definition("match.weight.skill", "匹配算法 · 技能权重", "50",
                    "人岗匹配四维中「技能标签匹配度」的权重,默认 50(报告推荐值 50)", "NUMBER", null),
            new Definition("match.weight.direction", "匹配算法 · 方向权重", "20",
                    "人岗匹配四维中「同学院方向一致」的权重,默认 20", "NUMBER", null),
            new Definition("match.weight.hours", "匹配算法 · 时间权重", "15",
                    "人岗匹配四维中「每周可投入时间」的权重,默认 15", "NUMBER", null),
            new Definition("match.weight.competition", "匹配算法 · 竞赛类型权重", "15",
                    "人岗匹配四维中「同类竞赛经历」的权重,默认 15", "NUMBER", null),
            new Definition("match.proficiency.enabled", "技能熟练度参与匹配", "ON",
                    "是否按技能熟练度加权命中标签:ON 开启 / OFF 关闭(关闭后按命中比例计算)", "ENUM", List.of("ON", "OFF")),
            new Definition("assessment.mode.default", "新岗位默认测评门槛", "REQUIRED",
                    "发布岗位时未指定测评门槛时使用:REQUIRED 必测 / OPTIONAL 选测 / AFTER_APPLY 先申请后测",
                    "ENUM", List.of("REQUIRED", "OPTIONAL", "AFTER_APPLY")),
            new Definition("team.max.active", "同时在队上限", "1",
                    "一名学生同时可加入的有效团队数上限", "NUMBER", null),
            new Definition("application.cooldown.hours", "申请冷却时长(小时)", "24",
                    "申请被拒绝后,同一岗位需等待多少小时才能再次申请;填 0 表示不限制", "NUMBER", null),
            new Definition("application.leader.timeout.hours", "申请审核超时(小时)", "0",
                    "待审核申请超过该时长由系统自动关闭;填 0 表示不自动关闭", "NUMBER", null),
            new Definition("waitlist.expire.days", "候补有效期(天)", "0",
                    "候补申请超过该天数自动失效;填 0 表示不过期", "NUMBER", null),
            new Definition("waitlist.order", "候补递补顺序", "SCORE",
                    "候补递补排序规则:SCORE 综合分优先 / FIFO 申请先后优先", "ENUM", List.of("SCORE", "FIFO")),
            new Definition("ai.rate.limit.per.minute", "AI 每分钟提问上限", "8",
                    "单个用户每分钟最多发起的 AI 提问次数;填 0 表示不限制", "NUMBER", null),
            new Definition("ai.rate.limit.per.day", "AI 每日提问上限", "80",
                    "单个用户每天最多发起的 AI 提问次数;填 0 表示不限制", "NUMBER", null),
            new Definition("knowledge.sync.enabled", "知识库自动同步", "ON",
                    "是否定时把竞赛与已通过成果同步到知识库:ON 开启 / OFF 关闭", "ENUM", List.of("ON", "OFF")),
            new Definition("knowledge.sync.cron", "知识库同步时间", "0 30 3 * * *",
                    "自动同步执行时间(Spring Cron 六位:秒 分 时 日 月 周),默认每天 03:30 低峰执行",
                    "TEXT", null)
    );

    /** 运行时状态键:由同步任务写入,不在规则配置中展示,但需要跨重启保留 */
    private static final List<String> RUNTIME_KEYS = List.of(
            "knowledge.sync.last.time", "knowledge.sync.last.status", "knowledge.sync.last.result");

    private static final Map<String, Definition> DEFINITION_MAP = new LinkedHashMap<>();

    static {
        for (Definition definition : DEFINITIONS) {
            DEFINITION_MAP.put(definition.key(), definition);
        }
    }

    private final SystemConfigRepository repository;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @Override
    public void ensureDefaults() {
        for (Definition definition : DEFINITIONS) {
            SystemConfig existing = repository.findByKey(definition.key());
            if (existing == null) {
                SystemConfig config = new SystemConfig();
                config.setConfigKey(definition.key());
                config.setConfigValue(definition.defaultValue());
                config.setDescription(definition.description());
                repository.insert(config);
                cache.put(definition.key(), definition.defaultValue());
            } else {
                cache.put(definition.key(), existing.getConfigValue());
            }
        }
        for (String key : RUNTIME_KEYS) {
            SystemConfig existing = repository.findByKey(key);
            if (existing != null && existing.getConfigValue() != null) {
                cache.put(key, existing.getConfigValue());
            }
        }
    }

    @Override
    public List<SystemConfigItem> list() {
        List<SystemConfigItem> items = new ArrayList<>();
        for (Definition definition : DEFINITIONS) {
            items.add(new SystemConfigItem(definition.key(), definition.label(), getString(definition.key()),
                    definition.description(), definition.type(), definition.options()));
        }
        return items;
    }

    @Override
    public SystemConfigItem update(String key, String value) {
        Definition definition = DEFINITION_MAP.get(key);
        if (definition == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "规则配置项不存在");
        }
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "配置值不能为空");
        }
        if ("NUMBER".equals(definition.type())) {
            try {
                double number = Double.parseDouble(normalized);
                if (number < 0) {
                    throw new NumberFormatException("negative");
                }
            } catch (NumberFormatException e) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "该项需要填写不小于 0 的数字");
            }
        }
        if ("ENUM".equals(definition.type())) {
            String upper = normalized.toUpperCase(Locale.ROOT);
            if (definition.options() == null || !definition.options().contains(upper)) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "配置值不在允许范围内");
            }
            normalized = upper;
        }
        if ("knowledge.sync.cron".equals(key)) {
            try {
                CronExpression.parse(normalized);
            } catch (IllegalArgumentException e) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR,
                        "Cron 表达式不正确，请使用六位格式，例如 0 30 3 * * *");
            }
        }
        repository.update(key, normalized);
        cache.put(key, normalized);
        return new SystemConfigItem(definition.key(), definition.label(), normalized,
                definition.description(), definition.type(), definition.options());
    }

    @Override
    public String getString(String key) {
        String value = cache.get(key);
        if (value != null) {
            return value;
        }
        Definition definition = DEFINITION_MAP.get(key);
        return definition == null ? null : definition.defaultValue();
    }

    @Override
    public int getInt(String key) {
        try {
            return (int) Math.round(getDouble(key));
        } catch (NumberFormatException e) {
            Definition definition = DEFINITION_MAP.get(key);
            return definition == null ? 0 : (int) Math.round(Double.parseDouble(definition.defaultValue()));
        }
    }

    @Override
    public double getDouble(String key) {
        String value = getString(key);
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            Definition definition = DEFINITION_MAP.get(key);
            return definition == null ? 0 : Double.parseDouble(definition.defaultValue());
        }
    }

    @Override
    public void setValue(String key, String value) {
        if (repository.findByKey(key) == null) {
            SystemConfig config = new SystemConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setDescription("运行时状态");
            repository.insert(config);
        } else {
            repository.update(key, value);
        }
        cache.put(key, value);
    }
}
