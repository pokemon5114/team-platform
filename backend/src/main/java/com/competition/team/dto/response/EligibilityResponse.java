package com.competition.team.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 申请资格预检:能力门槛、名额余量与候补提示 */
@Data
public class EligibilityResponse {
    /** 是否具备申请资格(不满足时会给出 blockers) */
    private boolean eligible;
    /** 名额已满,提交后进入候补队列 */
    private boolean waitlistOnly;
    /** 能力档案完整度 0-100 */
    private int profileCompleteness;
    /** 岗位技能覆盖率 0-1 */
    private double skillCoverage;
    private List<String> matchedTags = new ArrayList<>();
    private List<String> missingTags = new ArrayList<>();
    /** 不满足门槛的原因 */
    private List<String> blockers = new ArrayList<>();
    /** 剩余名额 */
    private int remainingSlots;
    private int waitlistCount;
    private int approvedNumber;
    private int neededNumber;
    private Double matchScore;
    private boolean hasAssessment;
    /** 测评门槛: REQUIRED 必测 / OPTIONAL 选测 / AFTER_APPLY 先申请后测 */
    private String assessmentMode;
    /** 是否要求申请前完成测评 */
    private boolean assessmentRequired;
    private Double assessmentScore;
    private Double compositeScore;
}
