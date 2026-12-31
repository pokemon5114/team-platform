package com.competition.team.entity.enums;

/** 聊天互动类型:视频面试 / 语音通话 / 屏幕共享 / 预约面试 */
public enum ChatInteractionType {
    /** 视频面试 */
    VIDEO("视频面试"),
    /** 语音通话 */
    VOICE("语音通话"),
    /** 屏幕共享 */
    SCREEN("屏幕共享"),
    /** 预约面试 */
    INTERVIEW("预约面试");

    private final String label;

    ChatInteractionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ChatInteractionType of(String value) {
        for (ChatInteractionType type : values()) {
            if (type.name().equalsIgnoreCase(value)) {
                return type;
            }
        }
        return null;
    }
}
