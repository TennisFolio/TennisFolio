package com.tennisfolio.Tennisfolio.club.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Getter
@RequiredArgsConstructor
public class ClubDashboardMonthlyData {

    private final long activeMemberCount;
    private final long competitionCount;
    private final long memberRegistrationCount;
    private final long guestRegistrationCount;
    private final long participantCount;
    private final ClubDashboardMemberPage members;
    private final List<ClubDashboardMonthlyCompetition> competitions;
}
