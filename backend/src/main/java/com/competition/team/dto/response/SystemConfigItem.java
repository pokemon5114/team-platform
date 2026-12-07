package com.competition.team.dto.response;

import java.util.List;

/**
 * 规则配置项
 *
 * @param key         配置键
 * @param label       展示名称
 * @param value       当前值
 * @param description 规则说明
 * @param type        控件类型: NUMBER / ENUM
 * @param options     枚举可选值
 */
public record SystemConfigItem(String key,
                               String label,
                               String value,
                               String description,
                               String type,
                               List<String> options) {
}
