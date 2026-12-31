package com.tennisfolio.Tennisfolio.club.service;

import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMemberFilter;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMemberPage;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMonthlyData;
import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.repository.ClubDashboardQueryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubDashboardQueryServiceTest {

    @Mock ClubAccessService clubAccessService;
    @Mock ClubDashboardQueryRepository dashboardQueryRepository;
    ClubDashboardQueryService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-08-11T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new ClubDashboardQueryService(clubAccessService, dashboardQueryRepository, clock);
    }

    @Test
    void getDashboard_returnsSelectedMonthSummaryForAdmin() {
        ClubDashboardMonthlyData data = new ClubDashboardMonthlyData(
                10, 4, 7, 5, 7, new ClubDashboardMemberPage(List.of(), 0, 10, 10, 1), List.of()
        );
        when(clubAccessService.requireOperator("club-public-id", 10L)).thenReturn(club());
        when(dashboardQueryRepository.findMonthlyDashboardData(
                eq(100L), eq(LocalDateTime.of(2026, 8, 1, 0, 0)),
                eq(LocalDateTime.of(2026, 8, 31, 23, 59, 59, 999_999_999)),
                eq(ClubDashboardMemberFilter.PARTICIPATED), eq(1), eq(10)
        )).thenReturn(data);

        var response = service.getDashboard("club-public-id", 10L, YearMonth.of(2026, 8),
                ClubDashboardMemberFilter.PARTICIPATED, 1);

        assertThat(response.getPeriod().getYear()).isEqualTo(2026);
        assertThat(response.getPeriod().getMonth()).isEqualTo(8);
        assertThat(response.getMemberParticipation().getRate()).isEqualTo(70);
        assertThat(response.getMemberGuestRatio().getMemberRate()).isEqualTo(58);
        verify(clubAccessService).requireOperator("club-public-id", 10L);
    }

    @Test
    void getDashboard_returnsNextYearMonthSummaryBeforeYearEnds() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-29T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new ClubDashboardQueryService(clubAccessService, dashboardQueryRepository, clock);
        when(clubAccessService.requireOperator("club-public-id", 10L)).thenReturn(club());
        when(dashboardQueryRepository.findMonthlyDashboardData(
                100L, LocalDateTime.of(2027, 1, 1, 0, 0),
                LocalDateTime.of(2027, 1, 31, 23, 59, 59, 999_999_999),
                ClubDashboardMemberFilter.ALL, 0, 10
        )).thenReturn(monthlyData(2));

        var response = service.getDashboard("club-public-id", 10L, YearMonth.of(2027, 1),
                ClubDashboardMemberFilter.ALL, 0);

        assertThat(response.getPeriod().getYear()).isEqualTo(2027);
        assertThat(response.getPeriod().getMonth()).isEqualTo(1);
        assertThat(response.getCompetitionCount()).isEqualTo(2);
        assertThat(response.isHasCompetitionHistory()).isTrue();
    }

    @Test
    void getDashboard_returnsEmptySelectedFutureMonthWithoutFallingBack() {
        when(clubAccessService.requireOperator("club-public-id", 10L)).thenReturn(club());
        when(dashboardQueryRepository.findMonthlyDashboardData(
                100L, LocalDateTime.of(2026, 9, 1, 0, 0),
                LocalDateTime.of(2026, 9, 30, 23, 59, 59, 999_999_999),
                ClubDashboardMemberFilter.ALL, 0, 10
        )).thenReturn(monthlyData(0));

        var response = service.getDashboard("club-public-id", 10L, YearMonth.of(2026, 9),
                ClubDashboardMemberFilter.ALL, 0);

        assertThat(response.getPeriod().getMonth()).isEqualTo(9);
        assertThat(response.getCompetitionCount()).isZero();
        assertThat(response.getCompetitions()).isEmpty();
    }

    @Test
    void getDashboard_rejectsUnauthorizedFutureMonthBeforeLoadingData() {
        when(clubAccessService.requireOperator("club-public-id", 20L))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> service.getDashboard("club-public-id", 20L, YearMonth.of(2027, 1),
                ClubDashboardMemberFilter.ALL, 0))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(dashboardQueryRepository);
    }

    @Test
    void getDashboard_usesLatestCompetitionMonthWhenCurrentMonthHasNoCompetitions() {
        ClubDashboardMonthlyData emptyData = monthlyData(0);
        ClubDashboardMonthlyData latestData = monthlyData(2);
        when(clubAccessService.requireOperator("club-public-id", 10L)).thenReturn(club());
        when(dashboardQueryRepository.findMonthlyDashboardData(
                eq(100L), eq(LocalDateTime.of(2026, 8, 1, 0, 0)),
                eq(LocalDateTime.of(2026, 8, 31, 23, 59, 59, 999_999_999)),
                eq(ClubDashboardMemberFilter.ALL), eq(0), eq(10)
        )).thenReturn(emptyData);
        when(dashboardQueryRepository.findLatestActiveCompetitionStartAt(
                eq(100L), eq(LocalDateTime.of(2026, 8, 31, 23, 59, 59, 999_999_999))
        ))
                .thenReturn(LocalDateTime.of(2026, 7, 31, 19, 0));
        when(dashboardQueryRepository.findMonthlyDashboardData(
                eq(100L), eq(LocalDateTime.of(2026, 7, 1, 0, 0)),
                eq(LocalDateTime.of(2026, 7, 31, 23, 59, 59, 999_999_999)),
                eq(ClubDashboardMemberFilter.ALL), eq(0), eq(10)
        )).thenReturn(latestData);

        var response = service.getDashboard("club-public-id", 10L, null, ClubDashboardMemberFilter.ALL, 0);

        assertThat(response.getPeriod().getYear()).isEqualTo(2026);
        assertThat(response.getPeriod().getMonth()).isEqualTo(7);
        assertThat(response.isHasCompetitionHistory()).isTrue();
    }

    @Test
    void getDashboard_marksDashboardEmptyWhenNoCompetitionHistoryExists() {
        when(clubAccessService.requireOperator("club-public-id", 10L)).thenReturn(club());
        when(dashboardQueryRepository.findMonthlyDashboardData(
                eq(100L), eq(LocalDateTime.of(2026, 8, 1, 0, 0)),
                eq(LocalDateTime.of(2026, 8, 31, 23, 59, 59, 999_999_999)),
                eq(ClubDashboardMemberFilter.ALL), eq(0), eq(10)
        )).thenReturn(monthlyData(0));
        when(dashboardQueryRepository.findLatestActiveCompetitionStartAt(
                eq(100L), eq(LocalDateTime.of(2026, 8, 31, 23, 59, 59, 999_999_999))
        )).thenReturn(null);

        var response = service.getDashboard("club-public-id", 10L, null, ClubDashboardMemberFilter.ALL, 0);

        assertThat(response.isHasCompetitionHistory()).isFalse();
    }

    private static ClubDashboardMonthlyData monthlyData(long competitionCount) {
        return new ClubDashboardMonthlyData(
                10, competitionCount, 0, 0, 0, new ClubDashboardMemberPage(List.of(), 0, 10, 10, 1), List.of()
        );
    }

    private static Club club() {
        Club club = new Club("Morning Tennis", "Indoor club", 10L);
        ReflectionTestUtils.setField(club, "id", 100L);
        return club;
    }
}
