package com.tennisfolio.Tennisfolio.club.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class ClubDashboardMemberGuestRatio {

    private final long memberRegistrationCount;
    private final long guestRegistrationCount;
    private final int memberRate;
    private final int guestRate;
}
