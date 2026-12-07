package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.MatchPreferenceRequest;
import com.competition.team.dto.response.MatchPreferenceView;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.MatchPreferenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 双向志愿接口 */
@RestController
@RequestMapping("/api/v1/match")
@RequiredArgsConstructor
public class MatchController {

    private final MatchPreferenceService matchPreferenceService;
    private final AuthenticationFacade authenticationFacade;

    /** 填报志愿,数组顺序即优先级 */
    @PostMapping("/preferences")
    public Result<List<MatchPreferenceView>> save(@Valid @RequestBody MatchPreferenceRequest request) {
        return Result.success("志愿已保存",
                matchPreferenceService.save(authenticationFacade.getCurrentUserId(), request.recruitmentIds()));
    }

    @GetMapping("/preferences")
    public Result<List<MatchPreferenceView>> myPreferences() {
        return Result.success(matchPreferenceService.myPreferences(authenticationFacade.getCurrentUserId()));
    }
}
