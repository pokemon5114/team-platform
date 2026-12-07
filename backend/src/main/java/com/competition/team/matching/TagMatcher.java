package com.competition.team.matching;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 标签匹配器:计算用户技能标签与岗位要求的重合度
 */
public class TagMatcher {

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
}
