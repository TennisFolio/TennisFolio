package com.tennisfolio.Tennisfolio.matching.service;

import com.tennisfolio.Tennisfolio.common.ExceptionCode;
import com.tennisfolio.Tennisfolio.exception.NotFoundException;
import com.tennisfolio.Tennisfolio.matching.domain.MatchType;
import com.tennisfolio.Tennisfolio.matching.domain.GamePlayer;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleResult;
import com.tennisfolio.Tennisfolio.matching.domain.ScheduleGenerationRequest;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionCreateRequest;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionCreateResponse;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionUpdateRequest;
import com.tennisfolio.Tennisfolio.matching.dto.CompetitionUpdateResponse;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.entity.CompetitionEntry;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import com.tennisfolio.Tennisfolio.matching.service.fixed.SameGenderScheduleTargetCalculator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
public class CompetitionCommandService {
    private static final int MAX_PLAYER_COUNT = 40;
    private static final int MAX_COURT_COUNT = 10;
    private static final int MAX_ROUNDS = 20;
    private static final EnumSet<MatchType> SAME_GENDER_DOUBLES_TYPES = EnumSet.of(
            MatchType.MALE,
            MatchType.FEMALE
    );

    private final ClubCompetitionParticipants clubParticipants;
    private final CompetitionAdminAuthorizationService authorization;

    private final TennisMatchScheduler scheduler;
    private final CompetitionService competitionService;
    private final CompetitionEntryCommandService competitionEntryCommandService;
    private final GameService gameService;
    private final CompetitionStatService competitionStatService;
    private final CompetitionAdminTokenService competitionAdminTokenService;
    private final CompetitionRepository competitionRepository;
    private final SameGenderScheduleTargetCalculator sameGenderTargetCalculator = new SameGenderScheduleTargetCalculator();

    public CompetitionCommandService(
            TennisMatchScheduler scheduler,
            CompetitionService competitionService,
            CompetitionEntryCommandService competitionEntryCommandService,
            GameService gameService,
            CompetitionStatService competitionStatService,
            CompetitionAdminTokenService competitionAdminTokenService,
            CompetitionRepository competitionRepository,
            ClubCompetitionParticipants clubParticipants,
            CompetitionAdminAuthorizationService authorization
    ) {
        this.scheduler = scheduler;
        this.competitionService = competitionService;
        this.competitionEntryCommandService = competitionEntryCommandService;
        this.gameService = gameService;
        this.competitionStatService = competitionStatService;
        this.competitionAdminTokenService = competitionAdminTokenService;
        this.competitionRepository = competitionRepository;
        this.clubParticipants = clubParticipants;
        this.authorization = authorization;
    }

    @Transactional
    public CompetitionCreateResponse createCompetition(CompetitionCreateRequest request) {
        CompetitionCreationResult result = createCompetitionResult(request, null, false);
        return CompetitionCreateResponse.from(result.getCompetition(), result.getCompetitionAdminToken());
    }

    @Transactional
    public CompetitionCreateResponse createCompetition(CompetitionCreateRequest request, Long ownerUserId) {
        CompetitionCreationResult result = createCompetitionResult(request, ownerUserId, true);
        return CompetitionCreateResponse.from(result.getCompetition(), result.getCompetitionAdminToken());
    }

    @Transactional
    public CompetitionCreationResult createCompetitionResult(CompetitionCreateRequest request, Long ownerUserId) {
        return createCompetitionResult(request, ownerUserId, true);
    }

    @Transactional
    public CompetitionCreationResult createCompetitionResult(
            CompetitionCreateRequest request,
            Long ownerUserId,
            ScheduleGenerationRequest scheduleGenerationRequest
    ) {
        return createCompetitionResult(request, ownerUserId, true, scheduleGenerationRequest);
    }

    private CompetitionCreationResult createCompetitionResult(
            CompetitionCreateRequest request,
            Long ownerUserId,
            boolean ownerResolved
    ) {
        return createCompetitionResult(request, ownerUserId, ownerResolved, null);
    }

    private CompetitionCreationResult createCompetitionResult(
            CompetitionCreateRequest request,
            Long ownerUserId,
            boolean ownerResolved,
            ScheduleGenerationRequest scheduleGenerationRequest
    ) {
        CompetitionCreateRequest originalRequest = request;
        ClubCompetitionParticipants.Prepared prepared = null;
        if (request.getClubPublicId() != null) {
            prepared = clubParticipants.prepare(request, ownerUserId);
            request = prepared.request();
        } else if (request.isSkillBalancedSchedule() || request.getParticipants() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "참가자 선택과 실력 대진은 클럽에서 사용해 주세요.");
        }
        Competition.CompetitionMode mode = resolveMode(request.getMode());
        validateRequest(request, mode);

        int rounds = mode == Competition.CompetitionMode.CLUB_SESSION
                ? 1
                : calculateRounds(request.getTotalGames(), request.getCourtCount());
        long seed = scheduleGenerationRequest != null
                ? scheduleGenerationRequest.getSeed()
                : request.getSeed() != null
                ? request.getSeed()
                : ThreadLocalRandom.current().nextLong(1, 10000);

        Competition competition = ownerResolved
                ? competitionService.createCompetition(request, rounds, seed, ownerUserId)
                : competitionService.createCompetition(request, rounds, seed);

        if (prepared != null) competition.connectClub(prepared.club().getId(), originalRequest.getStartAt());

        Map<String, CompetitionEntry> entriesByPlayerKey = competitionEntryCommandService.createCompetitionEntries(competition, request);
        if (prepared != null) {
            clubParticipants.snapshot(prepared, entriesByPlayerKey);
            if (originalRequest.isSkillBalancedSchedule()) scheduleGenerationRequest = clubParticipants.schedule(prepared, seed);
        }
        int scheduleGames = mode == Competition.CompetitionMode.CLUB_SESSION ? rounds : request.getTotalGames();
        ScheduleResult result = scheduleGenerationRequest == null
                ? generateSchedule(request, mode, scheduleGames, seed)
                : scheduler.generateSchedule(scheduleGenerationRequest);
        assignCompetitionEntryIds(result, entriesByPlayerKey);

        Map<Long, CompetitionEntry> entriesById = entriesByPlayerKey.values().stream()
                .collect(Collectors.toMap(CompetitionEntry::getId, entry -> entry));
        gameService.saveSchedule(competition, result, entriesById);
        competitionStatService.createCompetitionStat(competition, result, entriesByPlayerKey);

        String competitionAdminToken = competitionAdminTokenService.createToken(competition.getPublicId());
        return new CompetitionCreationResult(competition, competitionAdminToken);
    }

    private ScheduleResult generateSchedule(
            CompetitionCreateRequest request,
            Competition.CompetitionMode mode,
            int scheduleGames,
            long seed
    ) {
        if (mode == Competition.CompetitionMode.FIXED_SCHEDULE && request.isSameGenderDoublesOnly()) {
            return scheduler.generateSchedule(
                    request.getMaleCount(),
                    request.getFemaleCount(),
                    request.getCourtCount(),
                    scheduleGames,
                    seed,
                    SAME_GENDER_DOUBLES_TYPES
            );
        }

        return scheduler.generateSchedule(
                request.getMaleCount(),
                request.getFemaleCount(),
                request.getCourtCount(),
                scheduleGames,
                seed
        );
    }

    private void assignCompetitionEntryIds(
            ScheduleResult result,
            Map<String, CompetitionEntry> entriesByPlayerKey
    ) {
        result.matches.forEach(match -> {
            match.teamA.forEach(player -> assignCompetitionEntryId(player, entriesByPlayerKey));
            match.teamB.forEach(player -> assignCompetitionEntryId(player, entriesByPlayerKey));
        });
    }

    private void assignCompetitionEntryId(GamePlayer player, Map<String, CompetitionEntry> entriesByPlayerKey) {
        CompetitionEntry entry = entriesByPlayerKey.get(player.id);
        if (entry == null) {
            throw new IllegalStateException("CompetitionEntry not found for schedule key: " + player.id);
        }
        player.competitionEntryId = entry.getId();
    }

    @Transactional
    public CompetitionUpdateResponse updateCompetition(
            String publicId,
            CompetitionUpdateRequest request,
            Long currentUserId,
            String adminToken
    ) {
        Competition competition = competitionService.updateCompetitionName(
                publicId, request.getName(), currentUserId, adminToken
        );
        return CompetitionUpdateResponse.from(competition);
    }

    @Transactional
    public void deleteOwnedCompetition(String publicId, Long ownerUserId) {
        Competition competition = competitionRepository
                .findByPublicIdAndOwnerUserId(publicId, ownerUserId)
                .orElseThrow(() -> new NotFoundException(ExceptionCode.NOT_FOUND));
        if (competition.getClubId() != null) authorization.validateManagementAccess(competition, ownerUserId, null);
        competition.delete(LocalDateTime.now());
    }

    @Transactional
    public void deleteCompetition(String publicId, Long currentUserId, String adminToken) {
        Competition competition = competitionRepository.findByPublicIdAndDeletedAtIsNullForUpdate(publicId)
                .orElseThrow(() -> new NotFoundException(ExceptionCode.NOT_FOUND));
        authorization.validateManagementAccess(competition, currentUserId, adminToken);
        competition.delete(LocalDateTime.now());
    }

    @Transactional
    public void claimCompetition(String publicId, Long ownerUserId, String adminToken) {
        Competition competition = competitionRepository
                .findByPublicIdAndDeletedAtIsNull(publicId)
                .orElseThrow(() -> new NotFoundException(ExceptionCode.NOT_FOUND));

        if (competition.getClubId() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "클럽 대진표는 개인 소유로 저장할 수 없습니다.");
        }
        if (ownerUserId.equals(competition.getOwnerUserId())) {
            return;
        }

        String tokenPublicId = competitionAdminTokenService.validateAndGetPublicId(adminToken);
        if (!publicId.equals(tokenPublicId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "관리자 권한이 올바르지 않습니다. 다시 로그인해 주세요."
            );
        }

        if (competition.getOwnerUserId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "이미 다른 계정에 저장된 경기입니다."
            );
        }

        competition.claimOwner(ownerUserId);
    }

    private void validateRequest(CompetitionCreateRequest request, Competition.CompetitionMode mode) {

        if (request.getMaleCount() < 0 || request.getFemaleCount() < 0) {
            throw new IllegalArgumentException("maleCount and femaleCount must be non-negative");
        }
        if (request.getCourtCount() <= 0) {
            throw new IllegalArgumentException("courtCount must be greater than 0");
        }
        if (request.getCourtCount() > MAX_COURT_COUNT) {
            throw new IllegalArgumentException("courtCount must be " + MAX_COURT_COUNT + " or less");
        }
        if (mode == Competition.CompetitionMode.FIXED_SCHEDULE) {
            if (request.getTotalGames() <= 0) {
                throw new IllegalArgumentException("totalGames must be greater than 0");
            }
            if (request.getTotalGames() > request.getCourtCount() * MAX_ROUNDS) {
                throw new IllegalArgumentException("totalGames must be courtCount * " + MAX_ROUNDS + " or less");
            }
        }

        int playerCount = request.getMaleCount() + request.getFemaleCount();

        if (playerCount < 4) {
            throw new IllegalArgumentException("at least 4 players are required");
        }
        if (playerCount > MAX_PLAYER_COUNT) {
            throw new IllegalArgumentException("player count must be " + MAX_PLAYER_COUNT + " or less");
        }
        if (playerCount < request.getCourtCount() * 4) {
            throw new IllegalArgumentException("player count must be at least courtCount * 4");
        }

        if (mode == Competition.CompetitionMode.FIXED_SCHEDULE && request.isSameGenderDoublesOnly()) {
            validateSameGenderDoublesOnly(request);
        }
    }

    private void validateSameGenderDoublesOnly(CompetitionCreateRequest request) {
        if (isIncludedGenderBelowDoublesMinimum(request)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "sameGenderDoublesOnly requires each included gender to have at least 4 players"
            );
        }

        if (sameGenderTargetCalculator.calculate(
                request.getMaleCount(),
                request.getFemaleCount(),
                request.getTotalGames()
        ).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "sameGenderDoublesOnly cannot allocate same-gender game counts for the requested player distribution"
            );
        }
    }

    private boolean isIncludedGenderBelowDoublesMinimum(CompetitionCreateRequest request) {
        return isIncludedButBelowDoublesMinimum(request.getMaleCount())
                || isIncludedButBelowDoublesMinimum(request.getFemaleCount());
    }

    private boolean isIncludedButBelowDoublesMinimum(int playerCount) {
        return playerCount > 0 && playerCount < 4;
    }

    private Competition.CompetitionMode resolveMode(String mode) {
        if (mode == null || mode.trim().isEmpty()) {
            return Competition.CompetitionMode.FIXED_SCHEDULE;
        }
        return Competition.CompetitionMode.valueOf(mode.trim().toUpperCase());
    }

    private int calculateRounds(int totalGames, int courtCount) {
        return (int) Math.ceil((double) totalGames / courtCount);
    }
}
