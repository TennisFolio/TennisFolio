package com.tennisfolio.Tennisfolio.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ClubMeetingParticipantBulkCreateRequest {
    private List<Long> clubMemberIds;
    private String attendanceStatus;
}
