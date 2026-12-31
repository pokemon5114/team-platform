package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.entity.Competition;
import com.competition.team.entity.enums.CompetitionStatus;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.CompetitionRequest;
import com.competition.team.dto.request.CompetitionStatusRequest;
import com.competition.team.security.RoleGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 竞赛信息接口(维护操作仅管理员) */
@RestController
@RequestMapping("/api/v1/competitions")
@RequiredArgsConstructor
public class CompetitionController {

    private final CompetitionRepository competitionRepository;
    private final RoleGuard roleGuard;

    /** 竞赛列表:管理员可见全部,其他用户仅可见已上架竞赛 */
    @GetMapping
    public Result<List<Competition>> list() {
        return Result.success(roleGuard.isAdmin()
                ? competitionRepository.findAll()
                : competitionRepository.findByStatus(CompetitionStatus.PUBLISHED));
    }

    @GetMapping("/{id}")
    public Result<Competition> detail(@PathVariable Long id) {
        Competition competition = competitionRepository.findById(id);
        if (competition == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "竞赛不存在");
        }
        return Result.success(competition);
    }

    /** 新增竞赛(管理员) */
    @PostMapping
    public Result<Competition> create(@Valid @RequestBody CompetitionRequest request) {
        roleGuard.requireAdmin();
        Competition competition = new Competition();
        apply(competition, request);
        competitionRepository.insert(competition);
        return Result.success("竞赛已创建", competitionRepository.findById(competition.getId()));
    }

    /** 更新竞赛(管理员) */
    @PutMapping("/{id}")
    public Result<Competition> update(@PathVariable Long id, @Valid @RequestBody CompetitionRequest request) {
        roleGuard.requireAdmin();
        Competition competition = competitionRepository.findById(id);
        if (competition == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "竞赛不存在");
        }
        apply(competition, request);
        competitionRepository.update(competition);
        return Result.success("更新成功", competitionRepository.findById(id));
    }

    /** 竞赛上下架(管理员) */
    @PutMapping("/{id}/status")
    public Result<Competition> updateStatus(@PathVariable Long id,
                                            @Valid @RequestBody CompetitionStatusRequest request) {
        roleGuard.requireAdmin();
        if (competitionRepository.findById(id) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "竞赛不存在");
        }
        competitionRepository.updateStatus(id, request.status());
        return Result.success(request.status() == CompetitionStatus.PUBLISHED ? "竞赛已上架" : "竞赛已下架",
                competitionRepository.findById(id));
    }

    /** 删除竞赛(管理员) */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        roleGuard.requireAdmin();
        if (competitionRepository.findById(id) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "竞赛不存在");
        }
        competitionRepository.deleteById(id);
        return Result.success("竞赛已删除", null);
    }

    private void apply(Competition competition, CompetitionRequest request) {
        competition.setName(request.name());
        competition.setSeason(request.season());
        competition.setDescription(request.description());
        competition.setCategory(request.category());
        competition.setSignUpStart(request.signUpStart());
        competition.setSignUpEnd(request.signUpEnd());
        competition.setMaxTeamSize(request.maxTeamSize() == null ? 5 : request.maxTeamSize());
        if (competition.getStatus() == null) {
            competition.setStatus(CompetitionStatus.PUBLISHED);
        }
    }
}
