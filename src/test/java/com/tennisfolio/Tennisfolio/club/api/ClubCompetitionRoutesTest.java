package com.tennisfolio.Tennisfolio.club.api;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.entity.ClubAccount;
import com.tennisfolio.Tennisfolio.club.entity.ClubAccountRole;
import com.tennisfolio.Tennisfolio.club.repository.ClubAccountRepository;
import com.tennisfolio.Tennisfolio.club.repository.ClubRepository;
import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.club.service.ClubCompetitionQueryService;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
    MockMvc mvc;

    @BeforeEach void setup() {
        clubs = mock(ClubRepository.class);
        accounts = mock(ClubAccountRepository.class);
        competitions = mock(CompetitionRepository.class);
        var service = new ClubCompetitionQueryService(new ClubAccessService(clubs, accounts), competitions);
        mvc = MockMvcBuilders.standaloneSetup(new ClubCompetitionController(service)).build();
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
}
