package com.tennisfolio.Tennisfolio.matching.service;

import com.tennisfolio.Tennisfolio.club.entity.Club;
import com.tennisfolio.Tennisfolio.club.entity.ClubMember;
import com.tennisfolio.Tennisfolio.club.entity.ClubMemberStatus;
import com.tennisfolio.Tennisfolio.club.entity.ClubSkillTier;
import com.tennisfolio.Tennisfolio.club.repository.ClubMemberRepository;
import com.tennisfolio.Tennisfolio.club.repository.ClubSkillTierRepository;
import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionCreateRequest;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionParticipantRequest;
import com.tennisfolio.Tennisfolio.matching.entity.CompetitionEntry;
import com.tennisfolio.Tennisfolio.matching.domain.GamePlayer;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleGenerationOptions;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleGenerationRequest;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleParticipant;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ClubCompetitionParticipants {
    private final ClubAccessService access;
    private final ClubMemberRepository members;
    private final ClubSkillTierRepository tiers;

    public ClubCompetitionParticipants(ClubAccessService access, ClubMemberRepository members, ClubSkillTierRepository tiers) {
        this.access = access;
        this.members = members;
        this.tiers = tiers;
    }

    public record Participant(Long memberId, String name, CompetitionEntry.Gender gender,
                              Long tierId, String tierName, Integer level) {}
    public record Prepared(Club club, CompetitionCreateRequest request, List<Participant> participants) {}

    public Prepared prepare(CompetitionCreateRequest request, Long currentUserId) {
        Club club = access.requireOperator(request.getClubPublicId(), currentUserId);
        if (request.getCompetitionName() == null || request.getCompetitionName().isBlank()
                || request.getCompetitionName().trim().length() > 50) throw invalid("대진표 이름은 1~50자로 입력해 주세요.");
        if (request.getStartAt() == null) throw invalid("운영 일시를 입력해 주세요.");
        if (request.getParticipants() == null || request.getParticipants().isEmpty()) throw invalid("참가자를 선택해 주세요.");
        if (request.getParticipants().size() > 40) throw invalid("참가자는 40명 이하로 선택해 주세요.");
        if (request.getMode() != null && !request.getMode().equalsIgnoreCase("FIXED_SCHEDULE")) {
            throw invalid("클럽 대진표는 고정 대진으로 생성해 주세요.");
        }
        Set<Long> selected = new HashSet<>();
        List<Participant> participants = new ArrayList<>();
        for (CompetitionParticipantRequest input : request.getParticipants()) {
            if (input == null) throw invalid("참가자 정보가 올바르지 않습니다.");
            participants.add(resolveParticipant(club, input, selected));
        }
        if (request.isSkillBalancedSchedule()) {
            List<String> missingTierNames = participants.stream().filter(p -> p.level() == null)
                    .map(Participant::name).toList();
            if (!missingTierNames.isEmpty()) {
                throw invalid("실력 등급을 설정해 주세요: " + String.join(", ", missingTierNames)
                        + ". 클럽원은 회원 정보에서, 게스트는 참가자 입력란에서 설정할 수 있어요.");
            }
        }
        List<String> male = participants.stream().filter(p -> p.gender() == CompetitionEntry.Gender.MALE).map(Participant::name).toList();
        List<String> female = participants.stream().filter(p -> p.gender() == CompetitionEntry.Gender.FEMALE).map(Participant::name).toList();
        CompetitionCreateRequest normalized = new CompetitionCreateRequest("FIXED_SCHEDULE", request.getCompetitionName().trim(),
                male.size(), female.size(), request.getCourtCount(), request.getTotalGames(), request.getSeed(), male, female,
                request.isSameGenderDoublesOnly());
        return new Prepared(club, normalized, participants);
    }

    private Participant resolveParticipant(Club club, CompetitionParticipantRequest input, Set<Long> selected) {
        ClubSkillTier tier;
        String name;
        CompetitionEntry.Gender gender;
        if (input.clubMemberId() != null) {
            if (!selected.add(input.clubMemberId())) throw invalid("클럽원을 중복 선택할 수 없습니다.");
            ClubMember member = members.findByClubAndIdAndMemberStatus(club, input.clubMemberId(), ClubMemberStatus.ACTIVE)
                    .orElseThrow(() -> invalid("이 클럽의 활성 회원만 선택할 수 있습니다."));
            name = member.getName();
            gender = CompetitionEntry.Gender.valueOf(member.getGender().name());
            tier = member.getSkillTier();
            if (input.skillTierId() != null && (tier == null || !input.skillTierId().equals(tier.getId()))) {
                throw invalid("클럽원 실력은 등록된 등급을 사용합니다.");
            }
        } else {
            name = input.playerName();
            try { gender = CompetitionEntry.Gender.valueOf(input.gender()); }
            catch (RuntimeException ex) { throw invalid("게스트 성별을 선택해 주세요."); }
            tier = input.skillTierId() == null ? null : tiers.findByClubIdAndIdIn(club.getId(), List.of(input.skillTierId()))
                    .stream().findFirst().orElseThrow(() -> invalid("이 클럽의 실력 등급만 사용할 수 있습니다."));
        }
        if (name == null || name.isBlank() || name.trim().length() > 9) throw invalid("참가자 이름은 1~9자로 입력해 주세요.");
        if (tier != null && !club.getId().equals(tier.getClub().getId())) throw invalid("다른 클럽의 실력 등급입니다.");
        return new Participant(input.clubMemberId(), name.trim(), gender, tier == null ? null : tier.getId(),
                tier == null ? null : tier.getName(), tier == null ? null : tier.getLevel());
    }

    public void snapshot(Prepared prepared, Map<String, CompetitionEntry> entries) {
        int male = 0, female = 0;
        for (Participant p : prepared.participants()) {
            String key = p.gender() == CompetitionEntry.Gender.MALE ? "M" + ++male : "F" + ++female;
            entries.get(key).snapshotParticipant(p.memberId(), p.tierId(), p.tierName(), p.level());
        }
    }

    public ScheduleGenerationRequest schedule(Prepared prepared, long seed) {
        int male = 0, female = 0;
        List<ScheduleParticipant> participants = new ArrayList<>();
        for (Participant p : prepared.participants()) {
            String key = p.gender() == CompetitionEntry.Gender.MALE ? "M" + ++male : "F" + ++female;
            participants.add(new ScheduleParticipant(key, GamePlayer.Gender.valueOf(p.gender().name()), p.level()));
        }
        CompetitionCreateRequest request = prepared.request();
        return new ScheduleGenerationRequest(participants, request.getCourtCount(), request.getTotalGames(), seed,
                new ScheduleGenerationOptions(request.isSameGenderDoublesOnly(), true));
    }

    private ResponseStatusException invalid(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
