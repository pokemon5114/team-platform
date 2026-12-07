package com.competition.team.dto.response;

import lombok.Data;

/** 看板分布/趋势数据点 */
@Data
public class DashboardPoint {
    private String label;
    private long value;

    public DashboardPoint() {
    }

    public DashboardPoint(String label, long value) {
        this.label = label;
        this.value = value;
    }
}
