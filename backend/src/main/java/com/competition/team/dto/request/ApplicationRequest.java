package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 提交入队申请请求 */
public record ApplicationRequest(
        @NotNull(message = "招募ID不能为空") Long recruitmentId,
        @NotBlank(message = "申请说明不能为空") String selfIntro,
        /** 佐证材料:作品/项目链接 */
        @Size(max = 500, message = "作品链接过长") String portfolioUrl,
        /** 佐证材料:附件原始文件名(先调用附件上传接口获得) */
        @Size(max = 255, message = "附件名过长") String attachmentName,
        /** 佐证材料:附件存储路径 */
        @Size(max = 500, message = "附件路径过长") String attachmentPath) {
}
