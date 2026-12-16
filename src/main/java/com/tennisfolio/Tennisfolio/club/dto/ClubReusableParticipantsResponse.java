package com.tennisfolio.Tennisfolio.club.dto;

import java.util.List;

public record ClubReusableParticipantsResponse(
        String competitionPublicId,
        List<Long> memberIds,
        ExcludedCounts excludedCounts
) {
    public record ExcludedCounts(int unverified, int inactiveEntry, int guest, int unavailableMember) {}
}
