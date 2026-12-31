package com.competition.team.matching;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 标签匹配器:计算用户技能标签与岗位要求的重合度
 *
 * <p>熟练度加权:报告 5.6 要求「命中标签按用户熟练度加权」。
 * 用户在每项技能上可声明熟练度 1-5,命中某项要求时按
 * {@code 1 + (熟练度 - 3) / 6} 折算该标签的贡献度,
 * 避免「了解 Vue」与「精通 Vue」得分相同。
 */
public class TagMatcher {

    /** 默认熟练度(未声明时按「一般熟练」处理) */
    public static final int DEFAULT_PROFICIENCY = 3;
    /** 熟练度上限 */
    public static final int MAX_PROFICIENCY = 5;

    /**
     * 返回岗位要求中用户已具备的标签(忽略大小写)
     */
    public static List<String> matchedTags(List<String> required, Set<String> userTags) {
        Set<String> lowerUserTags = userTags.stream()
                .map(tag -> tag == null ? "" : tag.trim().toLowerCase())
                .collect(Collectors.toSet());
        return required.stream()
                .filter(tag -> tag != null && !tag.isBlank())
                .filter(tag -> lowerUserTags.contains(tag.trim().toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * 返回岗位要求中用户尚不具备的标签(忽略大小写)
     */
    public static List<String> missingTags(List<String> required, Set<String> userTags) {
        Set<String> lowerUserTags = userTags.stream()
                .map(tag -> tag == null ? "" : tag.trim().toLowerCase())
                .collect(Collectors.toSet());
        return required.stream()
                .filter(tag -> tag != null && !tag.isBlank())
                .filter(tag -> !lowerUserTags.contains(tag.trim().toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * 匹配度:匹配标签数 / 要求标签数(无要求时为 1.0)
     */
    public static double matchRatio(List<String> required, Set<String> userTags) {
        if (required == null || required.isEmpty()) {
            return 1.0;
        }
        return (double) matchedTags(required, userTags).size() / required.size();
    }

    /**
     * 熟练度加权的匹配度:命中标签按其熟练度折算贡献度,再除以要求标签数。
     *
     * <p>权重刻度以「一般熟练(3 级)」为基准 1.0,每高出 1 级加 1/6,每低 1 级减 1/6:
     * 因此在未声明熟练度的历史数据上计算结果与原「命中比例」完全一致,
     * 只有当用户显式声明熟练度后,得分才会随熟练度变化。
     *
     * @param required     岗位技能要求
     * @param userTags     用户技能标签(键为标签名,忽略大小写)
     * @param proficiency  标签名 → 熟练度 1-5
     */
    public static double weightedMatchRatio(List<String> required, Set<String> userTags,
                                            Map<String, Integer> proficiency) {
        if (required == null || required.isEmpty()) {
            return 1.0;
        }
        double earned = 0;
        int counted = 0;
        for (String tag : required) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            counted++;
            if (!containsIgnoreCase(userTags, tag)) {
                continue;
            }
            earned += proficiencyWeight(proficiencyOf(proficiency, tag));
        }
        if (counted == 0) {
            return 1.0;
        }
        return Math.min(1.0, earned / counted);
    }

    /**
     * 熟练度折算权重:3 级为 1.0(刚好满足岗位要求),5 级为 1.33,1 级为 0.67。
     */
    public static double proficiencyWeight(int proficiency) {
        int clamped = Math.max(1, Math.min(MAX_PROFICIENCY, proficiency));
        return 1.0 + (clamped - DEFAULT_PROFICIENCY) / 6.0;
    }

    /** 标签是否在用户标签集合中(忽略大小写与首尾空格) */
    private static boolean containsIgnoreCase(Set<String> userTags, String tag) {
        if (userTags == null) {
            return false;
        }
        String target = tag.trim().toLowerCase();
        return userTags.stream()
                .filter(t -> t != null)
                .anyMatch(t -> t.trim().toLowerCase().equals(target));
    }

    /** 取标签熟练度,缺失或越界时回落到默认熟练度 */
    private static int proficiencyOf(Map<String, Integer> proficiency, String tag) {
        if (proficiency == null || proficiency.isEmpty()) {
            return DEFAULT_PROFICIENCY;
        }
        Integer value = proficiency.get(tag.trim());
        if (value == null) {
            // 标签名大小写可能不一致,再按忽略大小写找一次
            value = proficiency.entrySet().stream()
                    .filter(e -> e.getKey() != null && e.getKey().trim().equalsIgnoreCase(tag.trim()))
                    .map(Map.Entry::getValue)
                    .filter(v -> v != null)
                    .findFirst()
                    .orElse(null);
        }
        if (value == null) {
            return DEFAULT_PROFICIENCY;
        }
        return Math.max(1, Math.min(MAX_PROFICIENCY, value));
    }
}
