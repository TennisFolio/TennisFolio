package com.tennisfolio.Tennisfolio.matching.service;

import com.tennisfolio.Tennisfolio.matching.domain.MatchType;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleResult;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionCreateRequest;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionCreateResponse;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.entity.CompetitionEntry;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.Map;
import java.util.NoSuchElementException;

import static com.tennisfolio.Tennisfolio.matching.MatchingTestFixtures.clubSessionCompetition;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetitionCommandServiceTest {

    @Mock
    private TennisMatchScheduler scheduler;

    @Mock
    private CompetitionService competitionService;

    @Mock
    private CompetitionEntryCommandService competitionEntryCommandService;

    @Mock
    private GameService gameService;

    @Mock
    private CompetitionStatService competitionStatService;

    @Mock
    private CompetitionAdminTokenService competitionAdminTokenService;

    @Mock
    private CompetitionRepository competitionRepository;

    private CompetitionCommandService service;

    @BeforeEach
    void setUp() {
        service = new CompetitionCommandService(
                scheduler,
                competitionService,
                competitionEntryCommandService,
                gameService,
                competitionStatService,
                competitionAdminTokenService,
                competitionRepository,
                null,
                null
        );
    }

    @Test
    void createCompetition_returnsCompetitionAdminToken() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "CLUB_SESSION",
                "Club",
                4,
                4,
                2,
                1,
                136L,
                null,
                null
        );
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 1, 136L)).thenReturn(competition);
        when(scheduler.generateSchedule(4, 4, 2, 1, 136L)).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken("public-id")).thenReturn("creator-token");

        CompetitionCreateResponse response = service.createCompetition(request);

        assertEquals("public-id", response.getPublicId());
        assertEquals("creator-token", response.getEditToken());
        verify(competitionEntryCommandService).createCompetitionEntries(competition, request);
        verify(gameService).saveSchedule(competition, scheduleResult, entriesByPlayerName);
        verify(competitionStatService).createCompetitionStat(competition, scheduleResult, entriesByPlayerName);
    }

    @Test
    void createCompetition_passesOwnerUserIdWhenAuthenticated() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "CLUB_SESSION",
                "Club",
                4,
                4,
                2,
                1,
                136L,
                null,
                null
        );
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 1, 136L, 10L)).thenReturn(competition);
        when(scheduler.generateSchedule(4, 4, 2, 1, 136L)).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken("public-id")).thenReturn("creator-token");

        CompetitionCreateResponse response = service.createCompetition(request, 10L);

        assertEquals("public-id", response.getPublicId());
        verify(competitionService).createCompetition(request, 1, 136L, 10L);
    }

    @Test
    void createCompetitionResult_returnsCreatedCompetitionAndAdminToken() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "CLUB_SESSION",
                "Club",
                4,
                4,
                2,
                1,
                136L,
                null,
                null
        );
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 1, 136L, 10L)).thenReturn(competition);
        when(scheduler.generateSchedule(4, 4, 2, 1, 136L)).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken("public-id")).thenReturn("creator-token");

        CompetitionCreationResult result = service.createCompetitionResult(request, 10L);

        assertEquals(competition, result.getCompetition());
        assertEquals("creator-token", result.getCompetitionAdminToken());
        verify(competitionService).createCompetition(request, 1, 136L, 10L);
    }

    @Test
    void createCompetition_derivesRoundsFromTotalGamesForFixedSchedule() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                6,
                6,
                3,
                10,
                136L,
                null,
                null
        );
        Competition competition = new Competition("Fixed", 6, 6, 3, 4, 136L, Competition.CompetitionMode.FIXED_SCHEDULE);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 4, 136L)).thenReturn(competition);
        when(scheduler.generateSchedule(6, 6, 3, 10, 136L)).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken(competition.getPublicId())).thenReturn("creator-token");

        service.createCompetition(request);

        verify(competitionService).createCompetition(request, 4, 136L);
        verify(scheduler).generateSchedule(6, 6, 3, 10, 136L);
    }

    @Test
    void createCompetition_passesSameGenderOnlyPolicyForFixedSchedule() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                8,
                8,
                2,
                8,
                136L,
                null,
                null,
                true
        );
        Competition competition = new Competition("Fixed", 8, 8, 2, 4, 136L, Competition.CompetitionMode.FIXED_SCHEDULE);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 4, 136L)).thenReturn(competition);
        when(scheduler.generateSchedule(
                eq(8),
                eq(8),
                eq(2),
                eq(8),
                eq(136L),
                eq(EnumSet.of(MatchType.MALE, MatchType.FEMALE))
        )).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken(competition.getPublicId())).thenReturn("creator-token");

        service.createCompetition(request);

        verify(scheduler).generateSchedule(
                8,
                8,
                2,
                8,
                136L,
                EnumSet.of(MatchType.MALE, MatchType.FEMALE)
        );
        verify(scheduler, never()).generateSchedule(8, 8, 2, 8, 136L);
    }

    @Test
    void createCompetition_ignoresSameGenderOnlyForClubSession() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "CLUB_SESSION",
                "Club",
                4,
                4,
                2,
                1,
                136L,
                null,
                null,
                true
        );
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 1, 136L)).thenReturn(competition);
        when(scheduler.generateSchedule(4, 4, 2, 1, 136L)).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken("public-id")).thenReturn("creator-token");

        service.createCompetition(request);

        verify(scheduler).generateSchedule(4, 4, 2, 1, 136L);
        verify(scheduler, never()).generateSchedule(
                eq(4),
                eq(4),
                eq(2),
                eq(1),
                eq(136L),
                eq(EnumSet.of(MatchType.MALE, MatchType.FEMALE))
        );
    }

    @Test
    void createCompetition_rejectsSameGenderOnlyWhenIncludedMaleCountIsLessThanFour() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                3,
                8,
                1,
                1,
                136L,
                null,
                null,
                true
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createCompetition(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "남복·여복만 생성하려면 참가하는 성별마다 4명 이상이 필요해요. 현재 남자 3명, 여자 8명입니다. 인원을 조정하거나 옵션을 꺼 주세요.",
                exception.getReason()
        );
    }

    @Test
    void createCompetition_rejectsSameGenderOnlyWhenIncludedFemaleCountIsLessThanFour() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                8,
                3,
                1,
                1,
                136L,
                null,
                null,
                true
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createCompetition(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "남복·여복만 생성하려면 참가하는 성별마다 4명 이상이 필요해요. 현재 남자 8명, 여자 3명입니다. 인원을 조정하거나 옵션을 꺼 주세요.",
                exception.getReason()
        );
    }

    @Test
    void createCompetition_allowsSameGenderOnlyWhenFemaleCountIsZero() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                8,
                0,
                2,
                4,
                136L,
                null,
                null,
                true
        );
        Competition competition = new Competition("Fixed", 8, 0, 2, 2, 136L, Competition.CompetitionMode.FIXED_SCHEDULE);
        ScheduleResult scheduleResult = new ScheduleResult();
        Map<String, CompetitionEntry> entriesByPlayerName = Map.of();

        when(competitionService.createCompetition(request, 2, 136L)).thenReturn(competition);
        when(scheduler.generateSchedule(
                eq(8),
                eq(0),
                eq(2),
                eq(4),
                eq(136L),
                eq(EnumSet.of(MatchType.MALE, MatchType.FEMALE))
        )).thenReturn(scheduleResult);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(entriesByPlayerName);
        when(competitionAdminTokenService.createToken(competition.getPublicId())).thenReturn("creator-token");

        service.createCompetition(request);

        verify(scheduler).generateSchedule(
                8,
                0,
                2,
                4,
                136L,
                EnumSet.of(MatchType.MALE, MatchType.FEMALE)
        );
    }

    @Test
    void createCompetition_rejectsSameGenderOnlyWhenGameCountsCannotBeAllocated() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                5,
                5,
                1,
                5,
                136L,
                null,
                null,
                true
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createCompetition(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "남복·여복만으로는 현재 인원과 전체 경기 수를 고르게 배분할 수 없어요. 전체 경기 수를 바꾸거나 옵션을 꺼 주세요.",
                exception.getReason()
        );
        verify(scheduler, never()).generateSchedule(
                eq(5),
                eq(5),
                eq(1),
                eq(5),
                eq(136L),
                eq(EnumSet.of(MatchType.MALE, MatchType.FEMALE))
        );
    }

    @Test
    void createCompetition_rejectsNonPositiveTotalGamesForFixedSchedule() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                4,
                4,
                2,
                0,
                136L,
                null,
                null
        );

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.createCompetition(request));
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("전체 경기 수는 1경기 이상으로 입력해 주세요.", exception.getReason());
    }

    @Test
    void createCompetition_rejectsTotalGamesGreaterThanCourtCountTimesTwenty() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE",
                "Fixed",
                4,
                4,
                2,
                41,
                136L,
                null,
                null
        );

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.createCompetition(request));
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("현재 코트 수에서는 전체 경기 수를 40경기 이하로 입력해 주세요.", exception.getReason());
    }

    @Test
    void createCompetition_rejectsUnknownModeBeforeSaving() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "UNKNOWN", "Fixed", 4, 4, 2, 8, 136L, null, null
        );

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.createCompetition(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("대진 방식을 다시 선택해 주세요.", exception.getReason());
        verifyNoInteractions(competitionService);
    }

    @Test
    void createCompetition_explainsUnavailableScheduleWithoutSavingGames() {
        CompetitionCreateRequest request = new CompetitionCreateRequest(
                "FIXED_SCHEDULE", "Fixed", 4, 4, 2, 8, 136L, null, null
        );
        Competition competition = new Competition("Fixed", 4, 4, 2, 4, 136L, Competition.CompetitionMode.FIXED_SCHEDULE);
        NoSuchElementException failure = new NoSuchElementException("No valid match candidate");
        when(competitionService.createCompetition(request, 4, 136L)).thenReturn(competition);
        when(competitionEntryCommandService.createCompetitionEntries(competition, request)).thenReturn(Map.of());
        when(scheduler.generateSchedule(4, 4, 2, 8, 136L)).thenThrow(failure);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.createCompetition(request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertTrue(exception.getReason().contains("코트 수나 전체 경기 수를 바꿔"));
        assertSame(failure, exception.getCause());
        verifyNoInteractions(gameService, competitionStatService, competitionAdminTokenService);
    }
}
