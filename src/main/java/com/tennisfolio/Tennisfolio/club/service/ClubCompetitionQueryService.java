package com.tennisfolio.Tennisfolio.club.service;

import com.tennisfolio.Tennisfolio.matching.dto.CompetitionSummaryResponse;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class ClubCompetitionQueryService {
    private final ClubAccessService access;
    private final CompetitionRepository competitions;

    public ClubCompetitionQueryService(ClubAccessService access, CompetitionRepository competitions) {
        this.access = access;
        this.competitions = competitions;
    }

    @Transactional(readOnly = true)
    public List<CompetitionSummaryResponse> getCompetitions(String clubPublicId, Long currentUserId) {
        var club = access.requireOperator(clubPublicId, currentUserId);
        return competitions.findByClubIdAndDeletedAtIsNullOrderByStartAtDescIdDesc(club.getId())
                .stream().map(CompetitionSummaryResponse::from).toList();
    }
}
