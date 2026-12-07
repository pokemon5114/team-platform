package com.competition.team.service.interfaces;

import com.competition.team.dto.response.AiUsageView;

/** AI 用量统计:按消息记录聚合调用规模、成功率、耗时与 Token */
public interface AiUsageService {

    AiUsageView usage();
}
