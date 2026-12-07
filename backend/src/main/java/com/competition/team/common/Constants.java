package com.competition.team.common;

/**
 * 系统常量定义
 */
public final class Constants {

    private Constants() {
    }

    /** 默认页码 */
    public static final int DEFAULT_PAGE_NUM = 1;
    /** 默认每页条数 */
    public static final int DEFAULT_PAGE_SIZE = 10;
    /** 每页最大条数 */
    public static final int MAX_PAGE_SIZE = 100;
    /** 推荐列表默认条数 */
    public static final int RECOMMENDATION_LIMIT = 10;
    /** 排序值:推荐分数 */
    public static final String SORT_BY_SCORE = "score";

    /** 请求头 */
    public static final String HEADER_AUTHORIZATION = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";
    /** JWT 载荷中的用户 ID */
    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_ROLE = "role";
}
