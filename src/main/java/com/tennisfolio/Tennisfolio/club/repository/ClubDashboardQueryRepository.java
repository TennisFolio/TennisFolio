package com.tennisfolio.Tennisfolio.club.repository;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardData;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardGenderCount;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMemberActivity;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMemberFilter;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMemberPage;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMonthlyData;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardMonthlyCompetition;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardRecentCompetition;
import com.tennisfolio.Tennisfolio.club.dto.ClubDashboardSkillTierCount;
import com.tennisfolio.Tennisfolio.club.entity.QClubMember;
import com.tennisfolio.Tennisfolio.club.entity.QClubSkillTier;
import com.tennisfolio.Tennisfolio.club.entity.ClubMemberStatus;
import com.tennisfolio.Tennisfolio.common.Gender;
import com.tennisfolio.Tennisfolio.matching.entity.Competition.CompetitionStatus;
import com.tennisfolio.Tennisfolio.matching.entity.QCompetition;
import com.tennisfolio.Tennisfolio.matching.entity.QCompetitionEntry;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class ClubDashboardQueryRepository {

    private final JPAQueryFactory queryFactory;

    public ClubDashboardQueryRepository(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    public ClubDashboardData findDashboardData(Long clubId, LocalDateTime from, LocalDateTime to) {
        long activeMemberCount = countActiveMembers(clubId);
        List<ClubDashboardGenderCount> genderCounts = findGenderCounts(clubId);
        List<ClubDashboardSkillTierCount> skillTierCounts = findSkillTierCounts(clubId);
        long unclassifiedSkillMemberCount = countUnclassifiedSkillMembers(clubId);
        long competitionCount = countCompetitions(clubId, from, to);
        long memberRegistrationCount = countMemberRegistrations(clubId, from, to);
        long guestRegistrationCount = countGuestRegistrations(clubId, from, to);
        long participantCount = countParticipatingMembers(clubId, from, to);
        List<ClubDashboardRecentCompetition> recentCompetitions = findRecentCompetitions(clubId, from, to);

        return new ClubDashboardData(
                activeMemberCount,
                genderCounts,
                skillTierCounts,
                unclassifiedSkillMemberCount,
                competitionCount,
                memberRegistrationCount,
                guestRegistrationCount,
                participantCount,
                recentCompetitions
        );
    }

    public ClubDashboardMonthlyData findMonthlyDashboardData(
            Long clubId,
            LocalDateTime from,
            LocalDateTime to,
            ClubDashboardMemberFilter memberFilter,
            int page,
            int size
    ) {
        return new ClubDashboardMonthlyData(
                countActiveMembers(clubId),
                countCompetitions(clubId, from, to),
                countMemberRegistrations(clubId, from, to),
                countGuestRegistrations(clubId, from, to),
                countParticipatingMembers(clubId, from, to),
                findMemberActivities(clubId, from, to, memberFilter, page, size),
                findMonthlyCompetitions(clubId, from, to)
        );
    }

    public LocalDateTime findLatestActiveCompetitionStartAt(Long clubId, LocalDateTime to) {
        QCompetition competition = QCompetition.competition;
        return queryFactory
                .select(competition.startAt.max())
                .from(competition)
                .where(
                        competition.clubId.eq(clubId),
                        competition.deletedAt.isNull(),
                        competition.startAt.loe(to)
                )
                .fetchOne();
    }

    private ClubDashboardMemberPage findMemberActivities(
            Long clubId,
            LocalDateTime from,
            LocalDateTime to,
            ClubDashboardMemberFilter memberFilter,
            int page,
            int size
    ) {
        int normalizedPage = Math.max(page, 0);
        int normalizedSize = Math.max(size, 1);
        QClubMember clubMember = QClubMember.clubMember;
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        QCompetition competition = QCompetition.competition;
        List<Tuple> results = queryFactory
                .select(clubMember.id, clubMember.name, registration.count())
                .from(clubMember)
                .leftJoin(registration).on(
                        registration.clubMemberId.eq(clubMember.id),
                        verifiedRegistrationCondition(registration),
                        memberRegistrationCondition(registration),
                        registration.competition.id.in(
                                JPAExpressions.select(competition.id)
                                        .from(competition)
                                        .where(eligibleCompetitionCondition(competition, clubId, from, to))
                        )
                )
                .where(clubMember.club.id.eq(clubId), clubMember.memberStatus.eq(ClubMemberStatus.ACTIVE))
                .groupBy(clubMember.id, clubMember.name)
                .orderBy(registration.count().desc(), clubMember.name.asc(), clubMember.id.asc())
                .fetch();

        List<ClubDashboardMemberActivity> filteredMembers = results.stream()
                .map(result -> new ClubDashboardMemberActivity(
                        result.get(clubMember.id),
                        result.get(clubMember.name),
                        zeroIfNull(result.get(registration.count()))
                ))
                .filter(member -> matchesMemberFilter(member, memberFilter))
                .toList();
        long totalElements = filteredMembers.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / normalizedSize);
        int fromIndex = Math.min(normalizedPage * normalizedSize, filteredMembers.size());
        int toIndex = Math.min(fromIndex + normalizedSize, filteredMembers.size());

        return new ClubDashboardMemberPage(
                filteredMembers.subList(fromIndex, toIndex),
                normalizedPage,
                normalizedSize,
                totalElements,
                totalPages
        );
    }

    private boolean matchesMemberFilter(ClubDashboardMemberActivity member, ClubDashboardMemberFilter memberFilter) {
        return switch (memberFilter) {
            case ALL -> true;
            case PARTICIPATED -> member.getRegistrationCount() > 0;
            case NOT_PARTICIPATED -> member.getRegistrationCount() == 0;
        };
    }

    private List<ClubDashboardMonthlyCompetition> findMonthlyCompetitions(Long clubId, LocalDateTime from, LocalDateTime to) {
        QCompetition competition = QCompetition.competition;
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        BooleanExpression memberRegistration = verifiedRegistrationCondition(registration).and(memberRegistrationCondition(registration));
        BooleanExpression guestRegistration = verifiedRegistrationCondition(registration).and(guestRegistrationCondition(registration));
        NumberExpression<Long> memberRegistrationCount = new CaseBuilder().when(memberRegistration).then(1L).otherwise(0L).sum();
        NumberExpression<Long> guestRegistrationCount = new CaseBuilder().when(guestRegistration).then(1L).otherwise(0L).sum();

        return queryFactory
                .select(
                        competition.publicId,
                        competition.startAt,
                        competition.name,
                        competition.status,
                        memberRegistrationCount,
                        guestRegistrationCount
                )
                .from(competition)
                .leftJoin(registration).on(registration.competition.eq(competition))
                .where(eligibleCompetitionCondition(competition, clubId, from, to))
                .groupBy(competition.id, competition.publicId, competition.startAt, competition.name, competition.status)
                .orderBy(competition.startAt.asc(), competition.id.asc())
                .fetch()
                .stream()
                .map(result -> new ClubDashboardMonthlyCompetition(
                        result.get(competition.publicId),
                        result.get(competition.startAt),
                        result.get(competition.name),
                        result.get(competition.status),
                        zeroIfNull(result.get(memberRegistrationCount)),
                        zeroIfNull(result.get(guestRegistrationCount))
                ))
                .toList();
    }

    private long countActiveMembers(Long clubId) {
        QClubMember clubMember = QClubMember.clubMember;
        return zeroIfNull(queryFactory
                .select(clubMember.count())
                .from(clubMember)
                .where(clubMember.club.id.eq(clubId), clubMember.memberStatus.eq(ClubMemberStatus.ACTIVE))
                .fetchOne());
    }

    private List<ClubDashboardGenderCount> findGenderCounts(Long clubId) {
        QClubMember clubMember = QClubMember.clubMember;
        List<Tuple> results = queryFactory
                .select(clubMember.gender, clubMember.count())
                .from(clubMember)
                .where(clubMember.club.id.eq(clubId), clubMember.memberStatus.eq(ClubMemberStatus.ACTIVE))
                .groupBy(clubMember.gender)
                .fetch();
        Map<Gender, Long> countsByGender = results.stream()
                .collect(Collectors.toMap(
                        result -> result.get(clubMember.gender),
                        result -> zeroIfNull(result.get(clubMember.count()))
                ));

        return List.of(
                new ClubDashboardGenderCount(Gender.MALE, countsByGender.getOrDefault(Gender.MALE, 0L)),
                new ClubDashboardGenderCount(Gender.FEMALE, countsByGender.getOrDefault(Gender.FEMALE, 0L))
        );
    }

    private List<ClubDashboardSkillTierCount> findSkillTierCounts(Long clubId) {
        QClubSkillTier skillTier = QClubSkillTier.clubSkillTier;
        QClubMember clubMember = QClubMember.clubMember;
        List<Tuple> results = queryFactory
                .select(skillTier.id, skillTier.name, skillTier.level, clubMember.count())
                .from(skillTier)
                .leftJoin(clubMember).on(
                        clubMember.club.id.eq(clubId),
                        clubMember.memberStatus.eq(ClubMemberStatus.ACTIVE),
                        clubMember.skillTier.eq(skillTier)
                )
                .where(skillTier.club.id.eq(clubId))
                .groupBy(skillTier.id, skillTier.name, skillTier.level)
                .orderBy(skillTier.level.asc(), skillTier.id.asc())
                .fetch();

        return results.stream()
                .map(result -> new ClubDashboardSkillTierCount(
                        result.get(skillTier.id),
                        result.get(skillTier.name),
                        result.get(skillTier.level),
                        zeroIfNull(result.get(clubMember.count()))
                ))
                .toList();
    }

    private long countUnclassifiedSkillMembers(Long clubId) {
        QClubMember clubMember = QClubMember.clubMember;
        return zeroIfNull(queryFactory
                .select(clubMember.count())
                .from(clubMember)
                .where(clubMember.club.id.eq(clubId), clubMember.memberStatus.eq(ClubMemberStatus.ACTIVE), clubMember.skillTier.isNull())
                .fetchOne());
    }

    private long countCompetitions(Long clubId, LocalDateTime from, LocalDateTime to) {
        QCompetition competition = QCompetition.competition;
        return zeroIfNull(queryFactory.select(competition.count()).from(competition)
                .where(eligibleCompetitionCondition(competition, clubId, from, to)).fetchOne());
    }

    private long countMemberRegistrations(Long clubId, LocalDateTime from, LocalDateTime to) {
        QCompetition competition = QCompetition.competition;
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        return countRegistrations(clubId, from, to, memberRegistrationCondition(registration));
    }

    private long countGuestRegistrations(Long clubId, LocalDateTime from, LocalDateTime to) {
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        return countRegistrations(clubId, from, to, guestRegistrationCondition(registration));
    }

    private long countRegistrations(
            Long clubId,
            LocalDateTime from,
            LocalDateTime to,
            BooleanExpression participantCondition
    ) {
        QCompetition competition = QCompetition.competition;
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        return zeroIfNull(queryFactory
                .select(registration.count())
                .from(registration)
                .join(registration.competition, competition)
                .where(
                        eligibleCompetitionCondition(competition, clubId, from, to),
                        verifiedRegistrationCondition(registration),
                        participantCondition
                )
                .fetchOne());
    }

    private long countParticipatingMembers(Long clubId, LocalDateTime from, LocalDateTime to) {
        QCompetition competition = QCompetition.competition;
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        QClubMember member = QClubMember.clubMember;
        return zeroIfNull(queryFactory
                .select(registration.clubMemberId.countDistinct())
                .from(registration)
                .join(registration.competition, competition)
                .join(member).on(member.id.eq(registration.clubMemberId), member.club.id.eq(clubId), member.memberStatus.eq(ClubMemberStatus.ACTIVE))
                .where(
                        eligibleCompetitionCondition(competition, clubId, from, to),
                        verifiedRegistrationCondition(registration),
                        memberRegistrationCondition(registration)
                )
                .fetchOne());
    }

    private List<ClubDashboardRecentCompetition> findRecentCompetitions(Long clubId, LocalDateTime from, LocalDateTime to) {
        QCompetition competition = QCompetition.competition;
        QCompetitionEntry registration = QCompetitionEntry.competitionEntry;
        BooleanExpression memberRegistration = verifiedRegistrationCondition(registration).and(memberRegistrationCondition(registration));
        BooleanExpression guestRegistration = verifiedRegistrationCondition(registration).and(guestRegistrationCondition(registration));
        NumberExpression<Long> memberRegistrationCount =
                new CaseBuilder().when(memberRegistration).then(1L).otherwise(0L).sum();
        NumberExpression<Long> guestRegistrationCount =
                new CaseBuilder().when(guestRegistration).then(1L).otherwise(0L).sum();

        List<Tuple> results = queryFactory
                .select(
                        competition.publicId,
                        competition.startAt,
                        competition.name,
                        competition.status,
                        memberRegistrationCount,
                        guestRegistrationCount
                )
                .from(competition)
                .leftJoin(registration).on(registration.competition.eq(competition))
                .where(eligibleCompetitionCondition(competition, clubId, from, to))
                .groupBy(competition.id, competition.publicId, competition.startAt, competition.name, competition.status)
                .orderBy(competition.startAt.desc(), competition.id.desc())
                .limit(3)
                .fetch();

        List<ClubDashboardRecentCompetition> recentCompetitions = new ArrayList<>();
        for (Tuple result : results) {
            recentCompetitions.add(new ClubDashboardRecentCompetition(
                    result.get(competition.publicId),
                    result.get(competition.startAt),
                    result.get(competition.name),
                    result.get(competition.status),
                    zeroIfNull(result.get(memberRegistrationCount)),
                    zeroIfNull(result.get(guestRegistrationCount))
            ));
        }
        return recentCompetitions;
    }

    private BooleanExpression eligibleCompetitionCondition(QCompetition competition, Long clubId, LocalDateTime from, LocalDateTime to) {
        return competition.clubId.eq(clubId)
                .and(competition.deletedAt.isNull())
                .and(competition.startAt.between(from, to));
    }

    private BooleanExpression verifiedRegistrationCondition(QCompetitionEntry registration) {
        return registration.id.isNotNull().and(registration.registrationVerified.isTrue());
    }

    private BooleanExpression memberRegistrationCondition(QCompetitionEntry registration) {
        return registration.clubMemberId.isNotNull();
    }

    private BooleanExpression guestRegistrationCondition(QCompetitionEntry registration) {
        return registration.clubMemberId.isNull();
    }

    private long zeroIfNull(Long value) {
        return value == null ? 0L : value;
    }

}
