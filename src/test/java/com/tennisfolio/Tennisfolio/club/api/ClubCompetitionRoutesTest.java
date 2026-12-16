package com.tennisfolio.Tennisfolio.club.api;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.entity.ClubAccount;
import com.tennisfolio.Tennisfolio.club.entity.ClubAccountRole;
import com.tennisfolio.Tennisfolio.club.repository.ClubAccountRepository;
import com.tennisfolio.Tennisfolio.club.repository.ClubRepository;
import com.tennisfolio.Tennisfolio.club.repository.ClubMemberRepository;
import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.club.service.ClubCompetitionQueryService;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.entity.CompetitionEntry;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionEntryRepository;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import com.tennisfolio.Tennisfolio.club.entity.ClubMember;
import com.tennisfolio.Tennisfolio.club.entity.ClubMemberStatus;
import com.tennisfolio.Tennisfolio.common.Gender;
import com.tennisfolio.Tennisfolio.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ClubCompetitionRoutesTest {
    ClubRepository clubs;
    ClubAccountRepository accounts;
    CompetitionRepository competitions;
    CompetitionEntryRepository entries;
    ClubMemberRepository members;
    MockMvc mvc;

    @BeforeEach void setup() {
        clubs = mock(ClubRepository.class);
        accounts = mock(ClubAccountRepository.class);
        competitions = mock(CompetitionRepository.class);
        entries = mock(CompetitionEntryRepository.class);
        members = mock(ClubMemberRepository.class);
        var service = new ClubCompetitionQueryService(new ClubAccessService(clubs, accounts), competitions, entries, members);
        mvc = MockMvcBuilders.standaloneSetup(new ClubCompetitionController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test void operatorGetsCompetitionIdentifiersAndOperatingDates() throws Exception {
        Club club = new Club("Club", null, 10L);
        ReflectionTestUtils.setField(club, "id", 100L);
        when(clubs.findByPublicIdAndDeletedAtIsNull("club")).thenReturn(Optional.of(club));
        when(accounts.findByClubAndAccountId(club, 10L)).thenReturn(Optional.of(new ClubAccount(club, 10L, ClubAccountRole.ADMIN)));
        Competition competition = new Competition("July", 4, 0, 1, 2, 1L, Competition.CompetitionMode.FIXED_SCHEDULE);
        competition.connectClub(100L, LocalDateTime.of(2026, 7, 1, 10, 0));
        when(competitions.findByClubIdAndDeletedAtIsNullOrderByStartAtDescIdDesc(100L)).thenReturn(List.of(competition));
        mvc.perform(get("/api/clubs/club/competitions").principal(new UsernamePasswordAuthenticationToken(10L, null, List.of())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].name").value("July"))
                .andExpect(jsonPath("$.data[0].publicId").value(competition.getPublicId()))
                .andExpect(jsonPath("$.data[0].startAt").exists());
    }

    @Test void anonymousAndNonOperatorCannotListClubCompetitions() throws Exception {
        mvc.perform(get("/api/clubs/club/competitions")).andExpect(status().isUnauthorized());
        Club club = new Club("Club", null, 10L);
        when(clubs.findByPublicIdAndDeletedAtIsNull("club")).thenReturn(Optional.of(club));
        when(accounts.findByClubAndAccountId(club, 11L)).thenReturn(Optional.empty());
        mvc.perform(get("/api/clubs/club/competitions").principal(new UsernamePasswordAuthenticationToken(11L, null, List.of())))
                .andExpect(status().isForbidden());
        verifyNoInteractions(competitions);
    }

    @ParameterizedTest
    @EnumSource(ClubAccountRole.class)
    void operatorGetsFirstTenReusableCandidatesByDefault(ClubAccountRole role) throws Exception {
        givenOperator(role);
        Competition competition = new Competition("Recent", 4, 0, 1, 2, 1L, Competition.CompetitionMode.FIXED_SCHEDULE);
        var pageable = PageRequest.of(0, 10);
        when(competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, pageable))
                .thenReturn(new SliceImpl<>(List.of(competition), pageable, false));

        mvc.perform(get("/api/clubs/club/competitions/reuse-candidates").principal(operatorAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.competitions[0].publicId").value(competition.getPublicId()))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andExpect(jsonPath("$.data.page").value(0));
    }

    @Test
    void reusableCandidatePagesValidateAccessAndPageNumber() throws Exception {
        mvc.perform(get("/api/clubs/club/competitions/reuse-candidates")).andExpect(status().isUnauthorized());
        Club club = givenOperator(ClubAccountRole.ADMIN);
        mvc.perform(get("/api/clubs/club/competitions/reuse-candidates").param("page", "-1").principal(operatorAuthentication()))
                .andExpect(status().isBadRequest());
        when(accounts.findByClubAndAccountId(club, 10L)).thenReturn(Optional.empty());
        mvc.perform(get("/api/clubs/club/competitions/reuse-candidates").principal(operatorAuthentication()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(competitions, entries, members);
    }

    @Test
    void operatorCanRequestNextReusableCandidatePage() throws Exception {
        givenOperator(ClubAccountRole.ADMIN);
        var pageable = PageRequest.of(1, 10);
        when(competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, pageable))
                .thenReturn(new SliceImpl<>(List.of(), pageable, false));

        mvc.perform(get("/api/clubs/club/competitions/reuse-candidates").param("page", "1").principal(operatorAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.competitions").isEmpty())
                .andExpect(jsonPath("$.data.page").value(1));
    }

    @ParameterizedTest
    @EnumSource(ClubAccountRole.class)
    void operatorGetsOnlyReusableIdsAndExclusionCounts(ClubAccountRole role) throws Exception {
        Club club = givenOperator(role);
        Competition competition = givenCompetition(100L);
        ClubMember member = new ClubMember(club, "Current name", Gender.MALE, null, "Private contact", "Private memo");
        ReflectionTestUtils.setField(member, "id", 21L);
        CompetitionEntry registered = new CompetitionEntry(competition, "Previous name", CompetitionEntry.Gender.MALE);
        registered.snapshotParticipant(21L, null, null, null);
        CompetitionEntry guest = new CompetitionEntry(competition, "Guest name", CompetitionEntry.Gender.FEMALE);
        when(entries.findByCompetitionIdOrderByIdAsc(200L)).thenReturn(List.of(registered, guest));
        when(members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE)).thenReturn(List.of(member));

        mvc.perform(get(reuseUrl(competition.getPublicId())).principal(operatorAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("0000"))
                .andExpect(jsonPath("$.data.competitionPublicId").value(competition.getPublicId()))
                .andExpect(jsonPath("$.data.memberIds.length()").value(1))
                .andExpect(jsonPath("$.data.memberIds[0]").value(21))
                .andExpect(jsonPath("$.data.excludedCounts.unverified").value(0))
                .andExpect(jsonPath("$.data.excludedCounts.inactiveEntry").value(0))
                .andExpect(jsonPath("$.data.excludedCounts.guest").value(1))
                .andExpect(jsonPath("$.data.excludedCounts.unavailableMember").value(0))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data.members").doesNotExist())
                .andExpect(jsonPath("$.data.editToken").doesNotExist());
    }

    @Test
    void emptyReusableParticipantsAreSuccessful() throws Exception {
        Club club = givenOperator(ClubAccountRole.ADMIN);
        Competition competition = givenCompetition(100L);
        when(entries.findByCompetitionIdOrderByIdAsc(200L)).thenReturn(List.of());
        when(members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE)).thenReturn(List.of());

        mvc.perform(get(reuseUrl(competition.getPublicId())).principal(operatorAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberIds").isEmpty())
                .andExpect(jsonPath("$.data.excludedCounts.guest").value(0));
    }

    @Test
    void anonymousAndNonOperatorCannotReadReusableParticipants() throws Exception {
        mvc.perform(get(reuseUrl("source"))).andExpect(status().isUnauthorized());
        Club club = new Club("Club", null, 10L);
        when(clubs.findByPublicIdAndDeletedAtIsNull("club")).thenReturn(Optional.of(club));
        when(accounts.findByClubAndAccountId(club, 10L)).thenReturn(Optional.empty());

        mvc.perform(get(reuseUrl("source")).principal(operatorAuthentication()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(competitions, entries, members);
    }

    @Test
    void missingOrDeletedClubReturnsNotFound() throws Exception {
        when(clubs.findByPublicIdAndDeletedAtIsNull("club")).thenReturn(Optional.empty());

        mvc.perform(get(reuseUrl("source")).principal(operatorAuthentication()))
                .andExpect(status().isNotFound());
        verifyNoInteractions(accounts, competitions, entries, members);
    }

    @Test
    void missingOrDeletedCompetitionReturnsNotFound() throws Exception {
        givenOperator(ClubAccountRole.ADMIN);
        when(competitions.findByPublicIdAndDeletedAtIsNull("missing")).thenReturn(Optional.empty());

        mvc.perform(get(reuseUrl("missing")).principal(operatorAuthentication()))
                .andExpect(status().isNotFound());
        verifyNoInteractions(entries, members);
    }

    @Test
    void otherClubCompetitionReturnsNotFoundWithoutReadingParticipants() throws Exception {
        givenOperator(ClubAccountRole.ADMIN);
        Competition competition = givenCompetition(300L);

        mvc.perform(get(reuseUrl(competition.getPublicId())).principal(operatorAuthentication()))
                .andExpect(status().isNotFound());
        verifyNoInteractions(entries, members);
    }

    @Test
    void nonFixedCompetitionReturnsNotFoundWithoutReadingParticipants() throws Exception {
        givenOperator(ClubAccountRole.ADMIN);
        Competition competition = givenCompetition(100L);
        ReflectionTestUtils.setField(competition, "mode", Competition.CompetitionMode.CLUB_SESSION);

        mvc.perform(get(reuseUrl(competition.getPublicId())).principal(operatorAuthentication()))
                .andExpect(status().isNotFound());
        verifyNoInteractions(entries, members);
    }

    private Club givenOperator(ClubAccountRole role) {
        Club club = new Club("Club", null, 10L);
        ReflectionTestUtils.setField(club, "id", 100L);
        when(clubs.findByPublicIdAndDeletedAtIsNull("club")).thenReturn(Optional.of(club));
        when(accounts.findByClubAndAccountId(club, 10L)).thenReturn(Optional.of(new ClubAccount(club, 10L, role)));
        return club;
    }

    private Competition givenCompetition(Long clubId) {
        Competition competition = new Competition("Previous", 4, 0, 1, 2, 1L, Competition.CompetitionMode.FIXED_SCHEDULE);
        ReflectionTestUtils.setField(competition, "id", 200L);
        competition.connectClub(clubId, LocalDateTime.of(2026, 12, 1, 10, 0));
        when(competitions.findByPublicIdAndDeletedAtIsNull(competition.getPublicId())).thenReturn(Optional.of(competition));
        return competition;
    }

    private UsernamePasswordAuthenticationToken operatorAuthentication() {
        return new UsernamePasswordAuthenticationToken(10L, null, List.of());
    }

    private String reuseUrl(String competitionPublicId) {
        return "/api/clubs/club/competitions/" + competitionPublicId + "/reusable-participants";
    }
}
