package com.tennisfolio.Tennisfolio.club.service;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCompetitionCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCompetitionCreateResponse;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingCreateResponse;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingDetailResponse;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingUpdateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.ClubMeetingParticipantBulkCreateRequest;
import com.tennisfolio.Tennisfolio.meeting.dto.MeetingAttendanceResponse;
import com.tennisfolio.Tennisfolio.meeting.service.MeetingAttendanceCommandService;
import com.tennisfolio.Tennisfolio.meeting.service.MeetingCommandService;
import com.tennisfolio.Tennisfolio.meeting.service.MeetingCompetitionCreateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClubMeetingCommandService {

    private final ClubAccessService clubAccessService;
    private final MeetingCommandService meetingCommandService;
    private final MeetingCompetitionCreateService meetingCompetitionCreateService;
    private final MeetingAttendanceCommandService meetingAttendanceCommandService;

    public ClubMeetingCommandService(
            ClubAccessService clubAccessService,
            MeetingCommandService meetingCommandService,
            MeetingCompetitionCreateService meetingCompetitionCreateService,
            MeetingAttendanceCommandService meetingAttendanceCommandService
    ) {
        this.clubAccessService = clubAccessService;
        this.meetingCommandService = meetingCommandService;
        this.meetingCompetitionCreateService = meetingCompetitionCreateService;
        this.meetingAttendanceCommandService = meetingAttendanceCommandService;
    }

    @Transactional
    public List<MeetingAttendanceResponse> addClubMembers(
            String clubPublicId,
            String meetingPublicId,
            ClubMeetingParticipantBulkCreateRequest request,
            Long currentUserId
    ) {
        Club club = clubAccessService.requireOperator(clubPublicId, currentUserId);
        return meetingAttendanceCommandService.addClubMembersAtomically(
                meetingPublicId,
                club.getId(),
                request,
                currentUserId
        );
    }

    @Transactional
    public MeetingCreateResponse createClubMeeting(
            String clubPublicId,
            MeetingCreateRequest request,
            Long currentUserId
    ) {
        Club club = clubAccessService.requireOperator(clubPublicId, currentUserId);
        return meetingCommandService.createClubMeeting(request, currentUserId, club.getId());
    }

    @Transactional
    public MeetingDetailResponse updateClubMeeting(
            String clubPublicId,
            String meetingPublicId,
            MeetingUpdateRequest request,
            Long currentUserId
    ) {
        Club club = clubAccessService.requireOperator(clubPublicId, currentUserId);
        return meetingCommandService.updateClubMeeting(meetingPublicId, club.getId(), request, currentUserId);
    }

    @Transactional
    public void deleteClubMeeting(String clubPublicId, String meetingPublicId, Long currentUserId) {
        Club club = clubAccessService.requireOperator(clubPublicId, currentUserId);
        meetingCommandService.deleteClubMeeting(meetingPublicId, club.getId());
    }

    @Transactional
    public MeetingCompetitionCreateResponse createClubMeetingCompetition(
            String clubPublicId,
            String meetingPublicId,
            MeetingCompetitionCreateRequest request,
            Long currentUserId
    ) {
        Club club = clubAccessService.requireOperator(clubPublicId, currentUserId);
        return meetingCompetitionCreateService.createClubMeetingCompetition(
                meetingPublicId,
                club.getId(),
                currentUserId,
                request
        );
    }

    @Transactional
    public void deleteClubMeetingCompetition(String clubPublicId, String meetingPublicId, Long currentUserId) {
        Club club = clubAccessService.requireOperator(clubPublicId, currentUserId);
        meetingCompetitionCreateService.deleteClubMeetingCompetition(meetingPublicId, club.getId());
    }
}
