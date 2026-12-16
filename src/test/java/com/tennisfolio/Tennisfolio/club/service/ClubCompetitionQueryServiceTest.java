package com.tennisfolio.Tennisfolio.club.service;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.entity.ClubMember;
import com.tennisfolio.Tennisfolio.club.entity.ClubMemberStatus;
import com.tennisfolio.Tennisfolio.club.repository.ClubMemberRepository;
import com.tennisfolio.Tennisfolio.common.Gender;
import com.tennisfolio.Tennisfolio.exception.NotFoundException;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.entity.CompetitionEntry;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionEntryRepository;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ClubCompetitionQueryServiceTest {
    private final ClubAccessService access = mock(ClubAccessService.class);
    private final CompetitionRepository competitions = mock(CompetitionRepository.class);
    private final CompetitionEntryRepository entries = mock(CompetitionEntryRepository.class);
    private final ClubMemberRepository members = mock(ClubMemberRepository.class);
    private final ClubCompetitionQueryService service = new ClubCompetitionQueryService(access, competitions, entries, members);
    private Club club;
    private Competition competition;

    @BeforeEach
    void setUp() {
        club = new Club("Club", null, 10L);
        ReflectionTestUtils.setField(club, "id", 100L);
        competition = new Competition("Previous", 4, 0, 1, 2, 1L, Competition.CompetitionMode.FIXED_SCHEDULE);
        ReflectionTestUtils.setField(competition, "id", 200L);
        competition.connectClub(100L, LocalDateTime.of(2026, 12, 1, 10, 0));
        when(access.requireOperator("club", 10L)).thenReturn(club);
    }

    @Test
    void loadsReusableCompetitionsInFixedPagesOfTen() {
        var pageable = PageRequest.of(1, 10);
        when(competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, pageable))
                .thenReturn(new SliceImpl<>(List.of(competition), pageable, false));

        var response = service.getReusableCompetitions("club", 10L, 1);

        assertThat(response.page()).isEqualTo(1);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.competitions()).extracting(item -> item.getPublicId())
                .containsExactly(competition.getPublicId());
        verify(competitions).findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, pageable);
        verifyNoInteractions(entries, members);
    }

    @Test
    void reportsMorePagesWithoutLoadingAllCompetitions() {
        var pageable = PageRequest.of(0, 10);
        var tenCompetitions = java.util.Collections.nCopies(10, competition);
        when(competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, pageable))
                .thenReturn(new SliceImpl<>(tenCompetitions, pageable, true));

        var response = service.getReusableCompetitions("club", 10L, 0);

        assertThat(response.competitions()).hasSize(10);
        assertThat(response.hasNext()).isTrue();
        assertThat(response.page()).isZero();
        verify(competitions, never()).findByClubIdAndDeletedAtIsNullOrderByStartAtDescIdDesc(any());
    }

    @Test
    void rejectsNegativePageBeforeReadingCompetitions() {
        assertThatThrownBy(() -> service.getReusableCompetitions("club", 10L, -1))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(competitions, entries, members);
    }

    @Test
    void returnsCurrentMemberIdsInEntryOrderWithoutChangingSnapshots() {
        givenSource();
        CompetitionEntry first = entry(22L, "Old name");
        CompetitionEntry second = entry(11L, "Other name");
        when(entries.findByCompetitionIdOrderByIdAsc(200L)).thenReturn(List.of(first, second, entry(22L, "Duplicate")));
        when(members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE))
                .thenReturn(List.of(member(11L, "Renamed"), member(22L, "Renamed too")));

        var response = service.getReusableParticipants("club", competition.getPublicId(), 10L);

        assertThat(response.competitionPublicId()).isEqualTo(competition.getPublicId());
        assertThat(response.memberIds()).containsExactly(22L, 11L);
        assertThat(response.excludedCounts().unavailableMember()).isZero();
        assertThat(first.getPlayerName()).isEqualTo("Old name");
        assertThat(second.getPlayerName()).isEqualTo("Other name");
        verify(members).findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE);
        verifyNoMoreInteractions(members);
        verify(entries, never()).save(any());
        verify(competitions, never()).save(any());
    }

    @Test
    void classifiesExcludedEntriesOnceAndNeverMatchesMembersByName() {
        givenSource();
        CompetitionEntry unverified = entry(null, "Same name");
        ReflectionTestUtils.setField(unverified, "registrationVerified", false);
        unverified.updateStatus(CompetitionEntry.EntryStatus.INACTIVE);
        CompetitionEntry inactive = entry(null, "Same name");
        inactive.updateStatus(CompetitionEntry.EntryStatus.INACTIVE);
        when(entries.findByCompetitionIdOrderByIdAsc(200L)).thenReturn(List.of(
                unverified, inactive, entry(null, "Same name"),
                entry(31L, "Suspended"), entry(32L, "Withdrawn"),
                entry(33L, "Other club"), entry(34L, "Deleted"), entry(11L, "Previous name")));
        when(members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE))
                .thenReturn(List.of(member(11L, "Same name")));

        var response = service.getReusableParticipants("club", competition.getPublicId(), 10L);

        assertThat(response.memberIds()).containsExactly(11L);
        assertThat(response.excludedCounts().unverified()).isEqualTo(1);
        assertThat(response.excludedCounts().inactiveEntry()).isEqualTo(1);
        assertThat(response.excludedCounts().guest()).isEqualTo(1);
        assertThat(response.excludedCounts().unavailableMember()).isEqualTo(4);
    }

    @Test
    void returnsEmptyMemberIdsWhenNoEntriesExist() {
        givenSource();
        when(entries.findByCompetitionIdOrderByIdAsc(200L)).thenReturn(List.of());
        when(members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE)).thenReturn(List.of());

        var response = service.getReusableParticipants("club", competition.getPublicId(), 10L);

        assertThat(response.memberIds()).isEmpty();
        assertThat(response.excludedCounts().unverified()).isZero();
        assertThat(response.excludedCounts().inactiveEntry()).isZero();
        assertThat(response.excludedCounts().guest()).isZero();
        assertThat(response.excludedCounts().unavailableMember()).isZero();
    }

    @Test
    void returnsEmptyMemberIdsWhenAllEntriesAreExcluded() {
        givenSource();
        when(entries.findByCompetitionIdOrderByIdAsc(200L)).thenReturn(List.of(entry(null, "Guest"), entry(31L, "Gone")));
        when(members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE)).thenReturn(List.of());

        var response = service.getReusableParticipants("club", competition.getPublicId(), 10L);

        assertThat(response.memberIds()).isEmpty();
        assertThat(response.excludedCounts().guest()).isEqualTo(1);
        assertThat(response.excludedCounts().unavailableMember()).isEqualTo(1);
    }

    @Test
    void checksOperatorBeforeReadingAnyCompetitionData() {
        when(access.requireOperator("club", 10L)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> service.getReusableParticipants("club", "source", 10L))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(competitions, entries, members);
    }

    @Test
    void rejectsMissingOrDeletedSourceBeforeReadingParticipants() {
        when(competitions.findByPublicIdAndDeletedAtIsNull("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getReusableParticipants("club", "missing", 10L))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(entries, members);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {300L})
    void rejectsUnlinkedOrOtherClubSource(Long sourceClubId) {
        competition.connectClub(sourceClubId, competition.getStartAt());
        givenSource();

        assertThatThrownBy(() -> service.getReusableParticipants("club", competition.getPublicId(), 10L))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(entries, members);
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(value = Competition.CompetitionMode.class, names = "CLUB_SESSION")
    void rejectsNonFixedOrLegacyMode(Competition.CompetitionMode mode) {
        ReflectionTestUtils.setField(competition, "mode", mode);
        givenSource();

        assertThatThrownBy(() -> service.getReusableParticipants("club", competition.getPublicId(), 10L))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(entries, members);
    }

    private void givenSource() {
        when(competitions.findByPublicIdAndDeletedAtIsNull(competition.getPublicId())).thenReturn(Optional.of(competition));
    }

    private CompetitionEntry entry(Long memberId, String snapshotName) {
        CompetitionEntry entry = new CompetitionEntry(competition, snapshotName, CompetitionEntry.Gender.MALE);
        entry.snapshotParticipant(memberId, null, null, null);
        return entry;
    }

    private ClubMember member(Long id, String name) {
        ClubMember member = new ClubMember(club, name, Gender.MALE, null, null, null);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }
}
