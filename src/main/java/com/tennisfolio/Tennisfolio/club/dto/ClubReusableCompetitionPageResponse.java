package com.tennisfolio.Tennisfolio.club.dto;

import com.tennisfolio.Tennisfolio.matching.dto.CompetitionSummaryResponse;
import java.util.List;

public record ClubReusableCompetitionPageResponse(
        List<CompetitionSummaryResponse> competitions, boolean hasNext, int page
) {}
