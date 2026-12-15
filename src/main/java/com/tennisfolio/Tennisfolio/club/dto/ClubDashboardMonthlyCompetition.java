package com.tennisfolio.Tennisfolio.club.dto;

import com.tennisfolio.Tennisfolio.matching.entity.Competition.CompetitionStatus;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Getter
@RequiredArgsConstructor
public class ClubDashboardMonthlyCompetition {

    private final String publicId;
    private final LocalDateTime startAt;
    private final String title;
    private final CompetitionStatus status;
    private final long memberRegistrationCount;
    private final long guestRegistrationCount;
}
