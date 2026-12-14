package com.tennisfolio.Tennisfolio.matching.service;

import com.tennisfolio.Tennisfolio.club.entity.*;
import com.tennisfolio.Tennisfolio.club.repository.*;
import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.common.Gender;
import com.tennisfolio.Tennisfolio.matching.dto.*;
import com.tennisfolio.Tennisfolio.matching.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClubCompetitionParticipantsTest {
    @Mock ClubAccessService access;
    @Mock ClubMemberRepository members;
    @Mock ClubSkillTierRepository tiers;
    ClubCompetitionParticipants service;
    Club club;

    @BeforeEach void setup() {
        service = new ClubCompetitionParticipants(access, members, tiers);
        club = new Club("Club", null, 1L);
        ReflectionTestUtils.setField(club, "id", 100L);
    }

    @Test void normalizesServerMemberIdentityAndSnapshotsSkillWithoutFollowingLaterChanges() {
        ClubSkillTier tier = new ClubSkillTier(club, "Gold", 3);
        ReflectionTestUtils.setField(tier, "id", 20L);
        ClubMember member = new ClubMember(club, "Alex", Gender.MALE, tier, null, null);
        when(access.requireOperator("club", 1L)).thenReturn(club);
        when(members.findByClubAndIdAndMemberStatus(club, 10L, ClubMemberStatus.ACTIVE)).thenReturn(Optional.of(member));
        CompetitionCreateRequest request = request(List.of(new CompetitionParticipantRequest(10L, "forged", "FEMALE", null)));
        var prepared = service.prepare(request, 1L);
        assertThat(prepared.request().getMaleCount()).isEqualTo(1);
        assertThat(prepared.request().getFemaleCount()).isZero();
        assertThat(prepared.request().getMalePlayerNames()).containsExactly("Alex");
        CompetitionEntry entry = new CompetitionEntry(null, "Alex", CompetitionEntry.Gender.MALE);
        service.snapshot(prepared, Map.of("M1", entry));
        tier.update("Changed", 1);
        member.clearSkillTier();
        assertThat(entry.getClubMemberId()).isEqualTo(10L);
        assertThat(entry.getSkillTierName()).isEqualTo("Gold");
        assertThat(entry.getSkillLevel()).isEqualTo(3);
    }

    @Test void rejectsDuplicateMemberSelection() {
        when(access.requireOperator("club", 1L)).thenReturn(club);
        when(members.findByClubAndIdAndMemberStatus(club, 10L, ClubMemberStatus.ACTIVE))
                .thenReturn(Optional.of(new ClubMember(club, "Alex", Gender.MALE, null, null, null)));
        var input = new CompetitionParticipantRequest(10L, null, null, null);
        assertThatThrownBy(() -> service.prepare(request(List.of(input, input)), 1L)).isInstanceOf(ResponseStatusException.class);
    }

    @Test void rejectsForeignOrInactiveMember() {
        when(access.requireOperator("club", 1L)).thenReturn(club);
        when(members.findByClubAndIdAndMemberStatus(club, 99L, ClubMemberStatus.ACTIVE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.prepare(request(List.of(new CompetitionParticipantRequest(99L, null, null, null))), 1L))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test void rejectsForeignGuestTier() {
        when(access.requireOperator("club", 1L)).thenReturn(club);
        when(tiers.findByClubIdAndIdIn(100L, List.of(50L))).thenReturn(List.of());
        assertThatThrownBy(() -> service.prepare(request(List.of(new CompetitionParticipantRequest(null, "Guest", "MALE", 50L))), 1L))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test void skillScheduleRequiresEveryParticipantTier() {
        when(access.requireOperator("club", 1L)).thenReturn(club);
        var request = request(List.of(new CompetitionParticipantRequest(null, "Guest", "MALE", null)));
        request.setSkillBalancedSchedule(true);
        assertThatThrownBy(() -> service.prepare(request, 1L)).isInstanceOf(ResponseStatusException.class);
    }

    @Test void rejectsNonOperatorBeforeResolvingParticipants() {
        when(access.requireOperator("club", 9L)).thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> service.prepare(request(List.of()), 9L)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(members, tiers);
    }

    private CompetitionCreateRequest request(List<CompetitionParticipantRequest> participants) {
        var request = new CompetitionCreateRequest("FIXED_SCHEDULE", "Club", 99, 99, 1, 6, 1L, null, null);
        request.setClubPublicId("club"); request.setStartAt(LocalDateTime.of(2026, 7, 1, 10, 0));
        request.setParticipants(participants); return request;
    }
}
