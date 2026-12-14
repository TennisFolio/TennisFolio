package com.tennisfolio.Tennisfolio.club.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Getter
@RequiredArgsConstructor
public class ClubDashboardResponse {

    private final ClubDashboardPeriod period;
    private final long activeMemberCount;
    private final long competitionCount;
    private final ClubDashboardMemberParticipation memberParticipation;
    private final ClubDashboardMemberGuestRatio memberGuestRatio;
    private final List<ClubDashboardMonthlyCompetition> competitions;
    private final boolean hasCompetitionHistory;
}
