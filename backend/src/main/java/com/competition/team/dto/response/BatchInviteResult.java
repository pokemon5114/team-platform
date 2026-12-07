package com.competition.team.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 批量邀请结果 */
@Data
public class BatchInviteResult {
    private int sent;
    private int skipped;
    private List<String> messages = new ArrayList<>();
}
