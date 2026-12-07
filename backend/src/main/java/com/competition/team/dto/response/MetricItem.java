package com.competition.team.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 统计指标项(名称 + 数量) */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetricItem {
    private String name;
    private Long cnt;

    public static MetricItem of(String name, Long cnt) {
        return new MetricItem(name, cnt);
    }
}
