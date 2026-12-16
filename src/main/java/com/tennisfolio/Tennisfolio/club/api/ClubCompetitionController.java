package com.tennisfolio.Tennisfolio.club.api;

import com.tennisfolio.Tennisfolio.club.dto.ClubReusableParticipantsResponse;
import com.tennisfolio.Tennisfolio.club.dto.ClubReusableCompetitionPageResponse;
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

    @GetMapping("/reuse-candidates")
    public ResponseDTO<ClubReusableCompetitionPageResponse> getReusableCompetitions(
            @PathVariable String clubPublicId, @RequestParam(defaultValue = "0") int page, Authentication auth
    ) {
        Long userId = auth != null && auth.getPrincipal() instanceof Long id ? id : null;
        return ResponseDTO.success(queryService.getReusableCompetitions(clubPublicId, userId, page));
    }

    @GetMapping("/{competitionPublicId}/reusable-participants")
    public ResponseDTO<ClubReusableParticipantsResponse> getReusableParticipants(
            @PathVariable String clubPublicId, @PathVariable String competitionPublicId, Authentication auth
    ) {
        Long userId = auth != null && auth.getPrincipal() instanceof Long id ? id : null;
        return ResponseDTO.success(queryService.getReusableParticipants(clubPublicId, competitionPublicId, userId));
    }
}
