package com.tennisfolio.Tennisfolio.matching.service;

import com.tennisfolio.Tennisfolio.club.entity.*;
import com.tennisfolio.Tennisfolio.club.repository.*;
import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.common.Gender;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleResult;
import com.tennisfolio.Tennisfolio.matching.dto.*;
import com.tennisfolio.Tennisfolio.matching.engine.*;
import com.tennisfolio.Tennisfolio.matching.entity.*;
import com.tennisfolio.Tennisfolio.matching.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClubCompetitionCreationTest {
    @Mock ClubAccessService access;
    @Mock ClubMemberRepository members;
    @Mock ClubSkillTierRepository tiers;
    @Mock CompetitionRepository competitions;
    @Mock CompetitionEntryRepository entries;
    @Mock CompetitionAdminTokenService tokens;
    @Mock GameService games;
    @Mock CompetitionStatService stats;
    CompetitionCommandService service;

    @BeforeEach void setup() {
        var authorization = new CompetitionAdminAuthorizationService(competitions, tokens, new BCryptPasswordEncoder(), access);
        var participantService = new ClubCompetitionParticipants(access, members, tiers);
        var skill = new SkillBalanceCalculator();
        var scheduler = new TennisMatchScheduler(new ConstraintChecker(), new ScoreCalculator(skill), new CandidateGenerator(), skill);
        service = new CompetitionCommandService(scheduler, new CompetitionService(competitions, authorization),
                new CompetitionEntryCommandService(competitions, entries, authorization), games, stats, tokens,
                competitions, participantService, authorization);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void createsClubCompetitionWithServerIdentityAndScheduleEntryIds(boolean skillBalanced) {
        Club club = new Club("Club", null, 10L);
        ReflectionTestUtils.setField(club, "id", 100L);
        ClubSkillTier tier = new ClubSkillTier(club, "Gold", 3);
        ReflectionTestUtils.setField(tier, "id", 30L);
        ClubMember member = new ClubMember(club, "Member", Gender.MALE, tier, null, null);
        when(access.requireOperator("club", 10L)).thenReturn(club);
        when(members.findByClubAndIdAndMemberStatus(club, 20L, ClubMemberStatus.ACTIVE)).thenReturn(Optional.of(member));
        when(tiers.findByClubIdAndIdIn(100L, List.of(30L))).thenReturn(List.of(tier));
        when(competitions.save(any())).thenAnswer(invocation -> {
            Competition competition = invocation.getArgument(0);
            ReflectionTestUtils.setField(competition, "id", 1L);
            return competition;
        });
        when(entries.saveAll(anyList())).thenAnswer(invocation -> {
            List<CompetitionEntry> values = invocation.getArgument(0);
            AtomicLong sequence = new AtomicLong();
            values.forEach(entry -> ReflectionTestUtils.setField(entry, "id", sequence.incrementAndGet()));
            return values;
        });
        when(tokens.createToken(anyString())).thenReturn("edit-token");
        var request = new CompetitionCreateRequest("FIXED_SCHEDULE", "Club", 0, 0, 1, 3, 136L, null, null);
        request.setClubPublicId("club");
        request.setStartAt(LocalDateTime.of(2026, 7, 1, 10, 0));
        request.setSkillBalancedSchedule(skillBalanced);
        request.setParticipants(List.of(new CompetitionParticipantRequest(20L, "forged", "FEMALE", null),
                new CompetitionParticipantRequest(null, "Guest1", "MALE", 30L),
                new CompetitionParticipantRequest(null, "Guest2", "MALE", 30L),
                new CompetitionParticipantRequest(null, "Guest3", "MALE", 30L)));

        CompetitionCreateResponse response = service.createCompetition(request, 10L);

        var competitionCaptor = ArgumentCaptor.forClass(Competition.class);
        var scheduleCaptor = ArgumentCaptor.forClass(ScheduleResult.class);
        verify(games).saveSchedule(competitionCaptor.capture(), scheduleCaptor.capture(), anyMap());
        Competition competition = competitionCaptor.getValue();
        assertThat(competition.getClubId()).isEqualTo(100L);
        assertThat(competition.getStartAt()).isEqualTo(request.getStartAt());
        assertThat(competition.getMaleCount()).isEqualTo(4);
        assertThat(response.getPublicId()).isEqualTo(competition.getPublicId());
        assertThat(response.getEditToken()).isEqualTo("edit-token");
        assertThat(scheduleCaptor.getValue().matches).hasSize(3).allSatisfy(match -> {
            assertThat(match.teamA).allSatisfy(player -> assertThat(player.competitionEntryId).isNotNull());
            assertThat(match.teamB).allSatisfy(player -> assertThat(player.competitionEntryId).isNotNull());
        });
    }

    @Test void formerCreatorCannotClaimOrDeleteClubCompetitionUsingOldToken() {
        Competition competition = new Competition("Club", 4, 0, 1, 2, 1L, Competition.CompetitionMode.FIXED_SCHEDULE, 10L);
        competition.connectClub(100L, LocalDateTime.now());
        when(competitions.findByPublicIdAndDeletedAtIsNull("public")).thenReturn(Optional.of(competition));
        when(competitions.findByPublicIdAndDeletedAtIsNullForUpdate("public")).thenReturn(Optional.of(competition));
        when(access.isOperator(100L, 10L)).thenReturn(false);
        assertThatThrownBy(() -> service.claimCompetition("public", 10L, "old-token"))
                .isInstanceOf(ResponseStatusException.class).extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> service.deleteCompetition("public", 10L, "old-token"))
                .isInstanceOf(ResponseStatusException.class).extracting("statusCode").isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(competition.isDeleted()).isFalse();
        verifyNoInteractions(tokens);
    }
}
