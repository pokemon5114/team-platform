package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.SkillTagManageRequest;
import com.competition.team.dto.response.SkillTagResponse;
import com.competition.team.entity.SkillTag;
import com.competition.team.repository.SkillTagRepository;
import com.competition.team.repository.UserSkillTagRepository;
import com.competition.team.security.RoleGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 技能标签库(维护操作仅管理员) */
@RestController
@RequestMapping("/api/v1/skills")
@RequiredArgsConstructor
public class SkillTagController {

    private final SkillTagRepository skillTagRepository;
    private final UserSkillTagRepository userSkillTagRepository;
    private final RoleGuard roleGuard;

    @GetMapping
    public Result<List<SkillTagResponse>> list() {
        return Result.success(skillTagRepository.findAll().stream()
                .map(SkillTagResponse::from)
                .toList());
    }

    /** 新增标签(管理员) */
    @PostMapping
    public Result<SkillTagResponse> create(@Valid @RequestBody SkillTagManageRequest request) {
        roleGuard.requireAdmin();
        if (skillTagRepository.findByTagName(request.tagName()) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "标签「" + request.tagName() + "」已存在");
        }
        SkillTag tag = new SkillTag();
        tag.setTagName(request.tagName());
        tag.setCategory(request.category() == null ? "其他" : request.category());
        tag.setDescription(request.description());
        skillTagRepository.insert(tag);
        return Result.success("标签已创建", SkillTagResponse.from(skillTagRepository.findById(tag.getId())));
    }

    /** 更新标签(管理员) */
    @PutMapping("/{id}")
    public Result<SkillTagResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody SkillTagManageRequest request) {
        roleGuard.requireAdmin();
        SkillTag tag = skillTagRepository.findById(id);
        if (tag == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "标签不存在");
        }
        SkillTag sameName = skillTagRepository.findByTagName(request.tagName());
        if (sameName != null && !sameName.getId().equals(id)) {
            throw BusinessException.of(ErrorCode.CONFLICT, "标签「" + request.tagName() + "」已存在");
        }
        tag.setTagName(request.tagName());
        tag.setCategory(request.category());
        tag.setDescription(request.description());
        skillTagRepository.update(tag);
        return Result.success("更新成功", SkillTagResponse.from(skillTagRepository.findById(id)));
    }

    /** 删除标签(管理员) */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        roleGuard.requireAdmin();
        if (skillTagRepository.findById(id) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "标签不存在");
        }
        if (userSkillTagRepository.countByTagId(id) > 0) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该标签已被用户使用,无法删除");
        }
        skillTagRepository.deleteById(id);
        return Result.success("标签已删除", null);
    }
}
