package com.competition.team.common.util;

import com.competition.team.common.Constants;

/**
 * 分页工具
 */
public final class PageUtils {

    private PageUtils() {
    }

    public static int normalizePageNum(Integer pageNum) {
        if (pageNum == null || pageNum < 1) {
            return Constants.DEFAULT_PAGE_NUM;
        }
        return pageNum;
    }

    public static int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return Constants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, Constants.MAX_PAGE_SIZE);
    }

    public static int offset(int pageNum, int pageSize) {
        return (pageNum - 1) * pageSize;
    }
}
