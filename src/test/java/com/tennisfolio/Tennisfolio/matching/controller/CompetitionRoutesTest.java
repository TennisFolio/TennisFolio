package com.tennisfolio.Tennisfolio.matching.controller;

import com.tennisfolio.Tennisfolio.matching.dto.*;
import com.tennisfolio.Tennisfolio.matching.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.LocalDateTime;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CompetitionRoutesTest {
    CompetitionCommandService command;
    MockMvc mvc;

    @BeforeEach void setup() {
        command = mock(CompetitionCommandService.class);
        mvc = MockMvcBuilders.standaloneSetup(new CompetitionController(command,
                mock(CompetitionQueryService.class), mock(CompetitionEntryCommandService.class),
                mock(CompetitionEntryQueryService.class), mock(CompetitionGameCommandService.class),
                mock(CompetitionAdminAuthorizationService.class))).build();
    }

    @Test void createRouteBindsClubParticipantsAndOnlyReturnsIdentifiers() throws Exception {
        when(command.createCompetition(any(), eq(10L))).thenReturn(new CompetitionCreateResponse("public", "edit"));
        mvc.perform(post("/api/competitions").principal(new UsernamePasswordAuthenticationToken(10L, null, List.of()))
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"competitionName":"Club","clubPublicId":"club","startAt":"2026-07-01T10:00:00",
                 "courtCount":1,"totalGames":6,"skillBalancedSchedule":true,
                 "participants":[{"clubMemberId":12},{"playerName":"Guest","gender":"FEMALE","skillTierId":30}]}
                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.publicId").value("public"))
                .andExpect(jsonPath("$.data.editToken").value("edit"))
                .andExpect(jsonPath("$.data.competitionAdminToken").doesNotExist())
                .andExpect(jsonPath("$.data.*").isArray());
        var captor = ArgumentCaptor.forClass(CompetitionCreateRequest.class);
        verify(command).createCompetition(captor.capture(), eq(10L));
        assertThat(captor.getValue().getClubPublicId()).isEqualTo("club");
        assertThat(captor.getValue().getStartAt()).isEqualTo(LocalDateTime.of(2026, 7, 1, 10, 0));
        assertThat(captor.getValue().getParticipants()).hasSize(2);
        assertThat(captor.getValue().isSkillBalancedSchedule()).isTrue();
    }

    @Test void removedMeetingApiHasNoRoute() throws Exception {
        mvc.perform(get("/api/meetings")).andExpect(status().isNotFound());
        mvc.perform(post("/api/meetings").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/clubs/club/meetings")).andExpect(status().isNotFound());
    }
}
