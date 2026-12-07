package com.competition.team.entity;

import com.competition.team.entity.enums.ApplicationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 入队申请 */
@Data
public class Application {
    private Long id;
    private Long recruitmentId;
    private Long userId;
    private Long teamId;
    private String selfIntro;
    /** 佐证材料:作品/项目链接 */
    private String portfolioUrl;
    /** 佐证材料:附件原始文件名 */
    private String attachmentName;
    /** 佐证材料:附件存储路径 */
    private String attachmentPath;
    private ApplicationStatus status;
    private String rejectReason;
    private LocalDateTime applyTime;
    private LocalDateTime handleTime;
}
