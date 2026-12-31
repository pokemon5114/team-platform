package com.competition.team.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前用户在该会话里能否发起音视频互动。
 *
 * <p>视频面试、语音通话、屏幕共享与预约面试只允许团队负责人与指导教师发起,
 * 候选人只能文字沟通。前端据此隐藏入口,后端在发起接口上做同样的校验。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatInteractionCapabilityView {
    /** 是否允许发起 */
    private boolean canInitiate;
    /** 不允许时的提示语,允许时为空 */
    private String hint;
}
