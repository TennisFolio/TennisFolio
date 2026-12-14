package com.tennisfolio.Tennisfolio.club.api;

import com.tennisfolio.Tennisfolio.club.service.ClubCompetitionQueryService;
import com.tennisfolio.Tennisfolio.common.response.ResponseDTO;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionSummaryResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/clubs/{clubPublicId}/competitions")
public class ClubCompetitionController {
    private final ClubCompetitionQueryService queryService;

    public ClubCompetitionController(ClubCompetitionQueryService queryService) {
        this.queryService = queryService;
    }
    @GetMapping
    public ResponseDTO<List<CompetitionSummaryResponse>> getCompetitions(@PathVariable String clubPublicId, Authentication auth) {
        Long userId = auth != null && auth.getPrincipal() instanceof Long id ? id : null;
        return ResponseDTO.success(queryService.getCompetitions(clubPublicId, userId));
    }
}
