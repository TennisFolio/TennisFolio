package com.tennisfolio.Tennisfolio.club.service;

import com.tennisfolio.Tennisfolio.club.dto.ClubReusableParticipantsResponse;
import com.tennisfolio.Tennisfolio.club.dto.ClubReusableCompetitionPageResponse;
import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.entity.ClubMember;
import com.tennisfolio.Tennisfolio.club.entity.ClubMemberStatus;
import com.tennisfolio.Tennisfolio.club.repository.ClubMemberRepository;
import com.tennisfolio.Tennisfolio.common.ExceptionCode;
import com.tennisfolio.Tennisfolio.exception.NotFoundException;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionSummaryResponse;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.entity.CompetitionEntry;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionEntryRepository;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ClubCompetitionQueryService {
    private final ClubAccessService access;
    private final CompetitionRepository competitions;
    private final CompetitionEntryRepository entries;
    private final ClubMemberRepository members;

    public ClubCompetitionQueryService(ClubAccessService access, CompetitionRepository competitions,
                                       CompetitionEntryRepository entries, ClubMemberRepository members) {
        this.access = access;
        this.competitions = competitions;
        this.entries = entries;
        this.members = members;
    }

    @Transactional(readOnly = true)
    public List<CompetitionSummaryResponse> getCompetitions(String clubPublicId, Long currentUserId) {
        var club = access.requireOperator(clubPublicId, currentUserId);
        return competitions.findByClubIdAndDeletedAtIsNullOrderByStartAtDescIdDesc(club.getId())
                .stream().map(CompetitionSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ClubReusableCompetitionPageResponse getReusableCompetitions(String clubPublicId, Long currentUserId, int page) {
        Club club = access.requireOperator(clubPublicId, currentUserId);
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지는 0 이상이어야 합니다.");
        }
        var result = competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                club.getId(), Competition.CompetitionMode.FIXED_SCHEDULE, PageRequest.of(page, 10));
        return new ClubReusableCompetitionPageResponse(
                result.getContent().stream().map(CompetitionSummaryResponse::from).toList(), result.hasNext(), page);
    }

    @Transactional(readOnly = true)
    public ClubReusableParticipantsResponse getReusableParticipants(
            String clubPublicId, String competitionPublicId, Long currentUserId
    ) {
        Club club = access.requireOperator(clubPublicId, currentUserId);
        Competition competition = findReusableCompetition(club, competitionPublicId);
        List<CompetitionEntry> sourceEntries = entries.findByCompetitionIdOrderByIdAsc(competition.getId());
        Set<Long> activeMemberIds = findActiveMemberIds(club);
        return collectReusableParticipants(competition.getPublicId(), sourceEntries, activeMemberIds);
    }

    private Competition findReusableCompetition(Club club, String competitionPublicId) {
        return competitions.findByPublicIdAndDeletedAtIsNull(competitionPublicId)
                .filter(competition -> club.getId().equals(competition.getClubId()))
                .filter(competition -> competition.getMode() == Competition.CompetitionMode.FIXED_SCHEDULE)
                .orElseThrow(() -> new NotFoundException(ExceptionCode.NOT_FOUND));
    }

    private Set<Long> findActiveMemberIds(Club club) {
        return members.findByClubAndMemberStatusOrderByIdAsc(club, ClubMemberStatus.ACTIVE)
                .stream().map(ClubMember::getId).collect(Collectors.toSet());
    }

    private ClubReusableParticipantsResponse collectReusableParticipants(
            String competitionPublicId, List<CompetitionEntry> sourceEntries, Set<Long> activeMemberIds
    ) {
        Set<Long> reusableMemberIds = new LinkedHashSet<>();
        int unverified = 0;
        int inactiveEntry = 0;
        int guest = 0;
        int unavailableMember = 0;

        for (CompetitionEntry entry : sourceEntries) {
            if (!entry.isRegistrationVerified()) {
                unverified++;
            } else if (entry.getStatus() != CompetitionEntry.EntryStatus.ACTIVE) {
                inactiveEntry++;
            } else if (entry.getClubMemberId() == null) {
                guest++;
            } else if (!activeMemberIds.contains(entry.getClubMemberId())) {
                unavailableMember++;
            } else {
                reusableMemberIds.add(entry.getClubMemberId());
            }
        }

        return new ClubReusableParticipantsResponse(competitionPublicId, List.copyOf(reusableMemberIds),
                new ClubReusableParticipantsResponse.ExcludedCounts(unverified, inactiveEntry, guest, unavailableMember));
    }
}
