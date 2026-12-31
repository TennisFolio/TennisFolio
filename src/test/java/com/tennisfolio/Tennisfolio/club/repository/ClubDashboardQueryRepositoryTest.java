package com.tennisfolio.Tennisfolio.club.repository;

import com.tennisfolio.Tennisfolio.club.entity.*;
import com.tennisfolio.Tennisfolio.club.dto.*;
import com.tennisfolio.Tennisfolio.common.Gender;
import com.tennisfolio.Tennisfolio.config.QuerydslConfig;
import com.tennisfolio.Tennisfolio.matching.entity.*;
import com.tennisfolio.Tennisfolio.matching.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({QuerydslConfig.class, ClubDashboardQueryRepository.class})
class ClubDashboardQueryRepositoryTest {
    @Autowired ClubRepository clubs;
    @Autowired ClubMemberRepository members;
    @Autowired CompetitionRepository competitions;
    @Autowired CompetitionEntryRepository entries;
    @Autowired GameRepository games;
    @Autowired GameEntryRepository gameEntries;
    @Autowired ClubDashboardQueryRepository dashboard;

    @Test
    void registrationsUseMemberIdsAndOperatingPeriodAndExcludeDeletedCompetitions() {
        Club club = clubs.saveAndFlush(new Club("Club", null, 1L));
        Club other = clubs.saveAndFlush(new Club("Other", null, 2L));
        ClubMember member = members.saveAndFlush(new ClubMember(club, "Alex", Gender.MALE, null, null, null));
        LocalDateTime from = LocalDateTime.of(2026, 7, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 7, 31, 23, 59, 59, 999999999);
        Competition first = competition(club, from);
        Competition last = competition(club, to);
        Competition deleted = competition(club, from.plusDays(1));
        deleted.delete(from.plusDays(2));
        competitions.saveAndFlush(deleted);
        CompetitionEntry participant = entry(first, "snapshot", member.getId());
        for (int round = 1; round <= 3; round++) {
            Game game = games.saveAndFlush(new Game(first, round, 1, Game.MatchType.MALE));
            gameEntries.saveAndFlush(new GameEntry(game, participant, GameEntry.Team.A));
        }
        entry(first, "Alex", null); // Same name is still a guest, never matched by name.
        entry(last, "renamed", member.getId());
        entry(deleted, "deleted", member.getId());
        entry(competition(club, from.minusNanos(1)), "before", member.getId());
        entry(competition(club, to.plusNanos(1)), "after", member.getId());
        entry(competition(other, from), "other", member.getId());

        ClubDashboardMonthlyData result = dashboard.findMonthlyDashboardData(club.getId(), from, to,
                ClubDashboardMemberFilter.ALL, 0, 10);
        assertThat(result.getCompetitionCount()).isEqualTo(2);
        assertThat(result.getMemberRegistrationCount()).isEqualTo(2);
        assertThat(result.getGuestRegistrationCount()).isEqualTo(1);
        assertThat(result.getParticipantCount()).isEqualTo(1);
        assertThat(result.getMembers().getContent().get(0).getRegistrationCount()).isEqualTo(2);
        assertThat(result.getCompetitions()).hasSize(2);
    }

    @Test
    void unverifiedHistoryIsExcludedAndWithdrawnMembersDoNotInflateActiveParticipationRate() {
        Club club = clubs.saveAndFlush(new Club("Club", null, 1L));
        ClubMember former = new ClubMember(club, "Former", Gender.MALE, null, null, null);
        former.changeStatus(ClubMemberStatus.WITHDRAWN, java.time.LocalDate.of(2026, 7, 1));
        members.saveAndFlush(former);
        LocalDateTime from = LocalDateTime.of(2026, 7, 1, 0, 0);
        Competition competition = competition(club, from);
        CompetitionEntry legacy = entry(competition, "Legacy", null);
        org.springframework.test.util.ReflectionTestUtils.setField(legacy, "registrationVerified", false);
        entries.saveAndFlush(legacy);
        entry(competition, "Former", former.getId());
        ClubDashboardMonthlyData result = dashboard.findMonthlyDashboardData(club.getId(), from, from.plusMonths(1),
                ClubDashboardMemberFilter.ALL, 0, 10);
        assertThat(result.getCompetitionCount()).isEqualTo(1);
        assertThat(result.getGuestRegistrationCount()).isZero();
        assertThat(result.getMemberRegistrationCount()).isEqualTo(1);
        assertThat(result.getParticipantCount()).isZero();
        assertThat(result.getMembers().getContent()).isEmpty();
    }

    @Test
    void nextYearMonthIncludesScheduledCompetitionsAndExcludesOtherMonthsClubsAndDeleted() {
        Club club = clubs.saveAndFlush(new Club("Club", null, 1L));
        Club other = clubs.saveAndFlush(new Club("Other", null, 2L));
        LocalDateTime from = LocalDateTime.of(2027, 1, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2027, 1, 31, 23, 59, 59, 999999999);
        Competition first = competition(club, from);
        Competition last = competition(club, to.withNano(0));
        competition(club, from.minusSeconds(1));
        competition(club, to.plusNanos(1));
        competition(other, from);
        Competition deleted = competition(club, from.plusDays(1));
        deleted.delete(from.minusDays(1));
        competitions.saveAndFlush(deleted);

        ClubDashboardMonthlyData result = dashboard.findMonthlyDashboardData(club.getId(), from, to,
                ClubDashboardMemberFilter.ALL, 0, 10);

        assertThat(result.getCompetitionCount()).isEqualTo(2);
        assertThat(result.getCompetitions()).extracting(ClubDashboardMonthlyCompetition::getPublicId)
                .containsExactly(first.getPublicId(), last.getPublicId());
    }

    private Competition competition(Club club, LocalDateTime at) {
        Competition c = new Competition("Competition", 4, 0, 1, 2, 1L, Competition.CompetitionMode.FIXED_SCHEDULE);
        c.connectClub(club.getId(), at);
        return competitions.saveAndFlush(c);
    }
    private CompetitionEntry entry(Competition competition, String name, Long memberId) {
        CompetitionEntry e = new CompetitionEntry(competition, name, CompetitionEntry.Gender.MALE);
        e.snapshotParticipant(memberId, null, null, null);
        return entries.saveAndFlush(e);
    }
}
