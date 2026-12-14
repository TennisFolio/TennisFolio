package com.tennisfolio.Tennisfolio.meeting.service;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.entity.ClubMember;
import com.tennisfolio.Tennisfolio.club.entity.ClubMemberStatus;
import com.tennisfolio.Tennisfolio.club.repository.ClubMemberRepository;
import com.tennisfolio.Tennisfolio.club.repository.ClubRepository;
import com.tennisfolio.Tennisfolio.club.repository.ClubSkillTierRepository;
import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.meeting.domain.AttendanceStatus;
import com.tennisfolio.Tennisfolio.meeting.domain.Gender;
import com.tennisfolio.Tennisfolio.meeting.domain.MeetingParticipantType;
import com.tennisfolio.Tennisfolio.meeting.dto.ClubMeetingParticipantBulkCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.entity.Meeting;
import com.tennisfolio.Tennisfolio.meeting.entity.MeetingAttendance;
import com.tennisfolio.Tennisfolio.meeting.repository.MeetingAttendanceRepository;
import com.tennisfolio.Tennisfolio.meeting.repository.MeetingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeetingAttendanceCommandServiceTest {
    @Mock MeetingRepository meetingRepository;
    @Mock MeetingAttendanceRepository attendanceRepository;
    @Mock ClubRepository clubRepository;
    @Mock ClubMemberRepository clubMemberRepository;
    @Mock ClubSkillTierRepository clubSkillTierRepository;
    @Mock ClubAccessService clubAccessService;
    @InjectMocks MeetingAttendanceCommandService service;

    Meeting meeting;
    ClubMember member;

    @BeforeEach
    void setUp() {
        Club club = new Club("Club", "Tennis", 10L);
        meeting = new Meeting(10L, "Meeting", LocalDateTime.of(2026, 12, 14, 14, 0),
                LocalDateTime.of(2026, 12, 14, 18, 0), null, 4, null, null, 1, 8);
        meeting.connectClub(100L);
        member = new ClubMember(club, "Member", Gender.MALE, null, null, null);
        ReflectionTestUtils.setField(member, "id", 1L);
        when(meetingRepository.findByPublicIdAndClubIdAndDeletedAtIsNullForUpdate("meeting-id", 100L))
                .thenReturn(Optional.of(meeting));
        when(clubAccessService.isOperator(100L, 10L)).thenReturn(true);
        when(clubRepository.findByIdAndDeletedAtIsNull(100L)).thenReturn(Optional.of(club));
        when(clubMemberRepository.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE))
                .thenReturn(List.of(member));
    }

    @Test
    void addClubMembers_allowsMemberWhenGuestAlreadyExists() {
        MeetingAttendance guest = new MeetingAttendance(meeting, "Guest", Gender.FEMALE, AttendanceStatus.ATTENDING);
        when(attendanceRepository.findByMeetingAndDeletedAtIsNullOrderByIdAsc(meeting)).thenReturn(List.of(guest));
        when(attendanceRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.addClubMembersAtomically("meeting-id", 100L, request(), 10L);

        assertThat(response).singleElement().satisfies(attendance -> {
            assertThat(attendance.getClubMemberId()).isEqualTo(1L);
            assertThat(attendance.getParticipantType()).isEqualTo("CLUB_MEMBER");
            assertThat(attendance.getParticipantName()).isEqualTo("Member");
        });
        assertThat(guest.getClubMemberId()).isNull();
        assertThat(guest.getParticipantType()).isEqualTo(MeetingParticipantType.GUEST);
    }

    @Test
    void addClubMembers_rejectsExistingMemberEvenWhenGuestComesFirst() {
        MeetingAttendance guest = new MeetingAttendance(meeting, "Guest", Gender.FEMALE, AttendanceStatus.ATTENDING);
        MeetingAttendance existing = new MeetingAttendance(meeting, "Member", Gender.MALE, AttendanceStatus.ATTENDING);
        existing.assignParticipant(MeetingParticipantType.CLUB_MEMBER, 1L);
        when(attendanceRepository.findByMeetingAndDeletedAtIsNullOrderByIdAsc(meeting))
                .thenReturn(List.of(guest, existing));

        assertThatThrownBy(() -> service.addClubMembersAtomically("meeting-id", 100L, request(), 10L))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(attendanceRepository, never()).saveAll(anyList());
    }

    @Test
    void addClubMembers_doesNotSaveWhenAttendingCapacityWouldBeExceeded() {
        when(attendanceRepository.findByMeetingAndDeletedAtIsNullOrderByIdAsc(meeting)).thenReturn(List.of());
        when(attendanceRepository.countByMeetingAndAttendanceStatusAndDeletedAtIsNull(meeting, AttendanceStatus.ATTENDING))
                .thenReturn(4L);

        assertThatThrownBy(() -> service.addClubMembersAtomically("meeting-id", 100L, request(), 10L))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(attendanceRepository, never()).saveAll(anyList());
    }

    private static ClubMeetingParticipantBulkCreateRequest request() {
        return new ClubMeetingParticipantBulkCreateRequest(List.of(1L), "ATTENDING");
    }
}
