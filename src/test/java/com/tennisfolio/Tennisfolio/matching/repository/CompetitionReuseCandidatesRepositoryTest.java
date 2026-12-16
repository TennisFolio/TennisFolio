package com.tennisfolio.Tennisfolio.matching.repository;

import com.tennisfolio.Tennisfolio.config.QuerydslConfig;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(QuerydslConfig.class)
class CompetitionReuseCandidatesRepositoryTest {
    @Autowired CompetitionRepository competitions;
    @Autowired EntityManager entityManager;

    @Test
    void pagesOnlyRetainedFixedCompetitionsOfTargetClubByCreationDateThenId() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 1, 10, 0);
        List<Long> expectedIds = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            Competition competition = save(100L, Competition.CompetitionMode.FIXED_SCHEDULE);
            expectedIds.add(competition.getId());
            // 운영일과 생성 순서는 반대이며 생성일 동률은 ID로 정렬한다.
            competition.connectClub(100L, base.plusDays(30 - index));
            competitions.saveAndFlush(competition);
            entityManager.createNativeQuery("UPDATE tb_competition SET CRT_DT = :createdAt WHERE COMPETITION_ID = :id")
                    .setParameter("createdAt", base.plusDays(index / 2))
                    .setParameter("id", competition.getId()).executeUpdate();
        }
        save(200L, Competition.CompetitionMode.FIXED_SCHEDULE);
        save(100L, Competition.CompetitionMode.CLUB_SESSION);
        Competition deleted = save(100L, Competition.CompetitionMode.FIXED_SCHEDULE);
        deleted.delete(base);
        competitions.saveAndFlush(deleted);
        entityManager.clear();
        Collections.reverse(expectedIds);

        var first = competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, PageRequest.of(0, 10));
        var second = competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, PageRequest.of(1, 10));

        assertThat(first.getContent()).extracting(Competition::getId).containsExactlyElementsOf(expectedIds.subList(0, 10));
        assertThat(first.hasNext()).isTrue();
        assertThat(second.getContent()).extracting(Competition::getId).containsExactlyElementsOf(expectedIds.subList(10, 12));
        assertThat(second.hasNext()).isFalse();
    }

    @Test
    void emptyClubHasNoNextPage() {
        var result = competitions.findByClubIdAndDeletedAtIsNullAndModeOrderByCreateDtDescIdDesc(
                100L, Competition.CompetitionMode.FIXED_SCHEDULE, PageRequest.of(0, 10));
        assertThat(result.getContent()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    private Competition save(Long clubId, Competition.CompetitionMode mode) {
        Competition competition = new Competition("Candidate", 4, 0, 1, 2, 1L, mode);
        competition.connectClub(clubId, LocalDateTime.of(2026, 12, 1, 10, 0));
        return competitions.saveAndFlush(competition);
    }
}
