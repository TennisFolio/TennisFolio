package com.tennisfolio.Tennisfolio.club.service;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCreateResponse;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCompetitionCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCompetitionCreateResponse;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingDetailResponse;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingUpdateRequest;
import com.tennisfolio.Tennisfolio.meeting.service.MeetingCommandService;
import com.tennisfolio.Tennisfolio.meeting.service.MeetingCompetitionCreateService;
import com.tennisfolio.Tennisfolio.meeting.service.MeetingAttendanceCommandService;
import com.tennisfolio.Tennisfolio.meeting.dto.ClubMeetingParticipantBulkCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingAttendanceResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubMeetingCommandServiceTest {

    @Mock
    ClubAccessService clubAccessService;

    @Mock
    MeetingCommandService meetingCommandService;

    @Mock
    MeetingCompetitionCreateService meetingCompetitionCreateService;

    @Mock
    MeetingAttendanceCommandService meetingAttendanceCommandService;

    @InjectMocks
    ClubMeetingCommandService service;

    @Test
    void createClubMeeting_checksAdminAndCreatesMeetingForClub() {
        Club club = club(100L);
        MeetingCreateRequest request = createRequest();
        when(clubAccessService.requireOperator("club-public-id", 10L)).thenReturn(club);
        when(meetingCommandService.createClubMeeting(request, 10L, 100L))
                .thenReturn(new MeetingCreateResponse("meeting-public-id"));

        MeetingCreateResponse response = service.createClubMeeting("club-public-id", request, 10L);

        verify(clubAccessService).requireOperator("club-public-id", 10L);
        verify(meetingCommandService).createClubMeeting(request, 10L, 100L);
        assertThat(response.getPublicId()).isEqualTo("meeting-public-id");
    }

    @Test
    void updateClubMeeting_checksAdminAndUpdatesMeetingForClub() {
        Club club = club(100L);
        MeetingUpdateRequest request = updateRequest();
        when(clubAccessService.requireOperator("club-public-id", 20L)).thenReturn(club);
        when(meetingCommandService.updateClubMeeting("meeting-public-id", 100L, request, 20L))
                .thenReturn(detailResponse(false));

        MeetingDetailResponse response = service.updateClubMeeting(
                "club-public-id",
                "meeting-public-id",
                request,
                20L
        );

        verify(meetingCommandService).updateClubMeeting("meeting-public-id", 100L, request, 20L);
        assertThat(response.getOwnedByCurrentUser()).isFalse();
    }

    @Test
    void deleteClubMeeting_checksAdminAndDeletesMeetingForClub() {
        Club club = club(100L);
        when(clubAccessService.requireOperator("club-public-id", 20L)).thenReturn(club);

        service.deleteClubMeeting("club-public-id", "meeting-public-id", 20L);

        verify(meetingCommandService).deleteClubMeeting("meeting-public-id", 100L);
    }

    @Test
    void createClubMeetingCompetition_checksAdminAndCreatesCompetitionForClubMeeting() {
        Club club = club(100L);
        MeetingCompetitionCreateRequest request = new MeetingCompetitionCreateRequest(true);
        when(clubAccessService.requireOperator("club-public-id", 20L)).thenReturn(club);
        when(meetingCompetitionCreateService.createClubMeetingCompetition(
                "meeting-public-id",
                100L,
                20L,
                request
        )).thenReturn(new MeetingCompetitionCreateResponse("competition-public-id"));

        MeetingCompetitionCreateResponse response = service.createClubMeetingCompetition(
                "club-public-id",
                "meeting-public-id",
                request,
                20L
        );

        verify(clubAccessService).requireOperator("club-public-id", 20L);
        verify(meetingCompetitionCreateService).createClubMeetingCompetition(
                "meeting-public-id",
                100L,
                20L,
                request
        );
        assertThat(response.getPublicId()).isEqualTo("competition-public-id");
    }

    @Test
    void deleteClubMeetingCompetition_checksAdminAndDeletesCompetitionForClubMeeting() {
        Club club = club(100L);
        when(clubAccessService.requireOperator("club-public-id", 20L)).thenReturn(club);

        service.deleteClubMeetingCompetition("club-public-id", "meeting-public-id", 20L);

        verify(clubAccessService).requireOperator("club-public-id", 20L);
        verify(meetingCompetitionCreateService).deleteClubMeetingCompetition("meeting-public-id", 100L);
    }

    @Test
    void addClubMembers_checksAdminAndDelegatesAtomicBulkRequest() {
        Club club = club(100L);
        ClubMeetingParticipantBulkCreateRequest request =
                new ClubMeetingParticipantBulkCreateRequest(List.of(1L, 2L), "ATTENDING");
        when(clubAccessService.requireOperator("club-public-id", 20L)).thenReturn(club);
        when(meetingAttendanceCommandService.addClubMembersAtomically(
                "meeting-public-id", 100L, request, 20L
        )).thenReturn(List.of());

        List<MeetingAttendanceResponse> response = service.addClubMembers(
                "club-public-id", "meeting-public-id", request, 20L
        );

        assertThat(response).isEmpty();
        verify(meetingAttendanceCommandService).addClubMembersAtomically(
                "meeting-public-id", 100L, request, 20L
        );
    }

    private static Club club(Long id) {
        Club club = new Club("Morning Tennis", "Indoor club", 10L);
        ReflectionTestUtils.setField(club, "id", id);
        return club;
    }

    private static MeetingCreateRequest createRequest() {
        return new MeetingCreateRequest(
                "Saturday doubles",
                LocalDateTime.of(2026, 7, 4, 10, 0),
                LocalDateTime.of(2026, 7, 4, 12, 0),
                "Indoor court",
                12,
                null,
                null,
                2,
                6
        );
    }

    private static MeetingUpdateRequest updateRequest() {
        return new MeetingUpdateRequest(
                "Sunday doubles",
                LocalDateTime.of(2026, 7, 5, 10, 0),
                LocalDateTime.of(2026, 7, 5, 12, 0),
                null,
                null,
                null,
                null,
                2,
                6
        );
    }

    private static MeetingDetailResponse detailResponse(boolean ownedByCurrentUser) {
        return new MeetingDetailResponse(
                "meeting-public-id",
                null,
                "Saturday doubles",
                LocalDateTime.of(2026, 7, 4, 10, 0),
                LocalDateTime.of(2026, 7, 4, 12, 0),
                null,
                null,
                null,
                null,
                2,
                6,
                "OPEN",
                ownedByCurrentUser,
                null,
                false,
                List.of()
        );
    }
}
