package com.tennisfolio.Tennisfolio.matching.service;

import com.tennisfolio.Tennisfolio.club.service.ClubAccessService;
import com.tennisfolio.Tennisfolio.exception.NotFoundException;
import com.tennisfolio.Tennisfolio.matching.entity.Competition;
import com.tennisfolio.Tennisfolio.matching.repository.CompetitionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static com.tennisfolio.Tennisfolio.matching.MatchingTestFixtures.clubSessionCompetition;
import static com.tennisfolio.Tennisfolio.matching.MatchingTestFixtures.ownedCompetition;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetitionAdminAuthorizationServiceTest {

    @Mock
    private CompetitionRepository competitionRepository;

    @Mock
    private CompetitionAdminTokenService tokenService;


    @Mock
    private ClubAccessService clubAccessService;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private CompetitionAdminAuthorizationService service;

    @BeforeEach
    void setUp() {
        service = new CompetitionAdminAuthorizationService(
                competitionRepository,
                tokenService,
                passwordEncoder,
                clubAccessService
        );
    }

    @Test
    void setAdminPassword_storesHashAndReturnsToken() {
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        assertFalse(competition.hasAdminPassword());
        when(competitionRepository.findByPublicIdAndDeletedAtIsNullForUpdate("public-id"))
                .thenReturn(Optional.of(competition));
        when(tokenService.validateAndGetPublicId("creator-token")).thenReturn("public-id");
        when(tokenService.createToken("public-id")).thenReturn("fresh-token");

        String token = service.setAdminPassword("public-id", null, "creator-token", "1234");

        assertEquals("fresh-token", token);
        assertTrue(competition.hasAdminPassword());
        assertNotEquals("1234", competition.getAdminPasswordHash());
        assertTrue(passwordEncoder.matches("1234", competition.getAdminPasswordHash()));
    }

    @Test
    void setAdminPassword_rejectsViewerWithoutAdminToken() {
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        when(competitionRepository.findByPublicIdAndDeletedAtIsNullForUpdate("public-id"))
                .thenReturn(Optional.of(competition));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.setAdminPassword("public-id", 10L, null, "1234")
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertFalse(competition.hasAdminPassword());
    }

    @Test
    void setAdminPassword_rejectsInvalidPasswordFormat() {
        Competition competition = ownedCompetition(1L, "public-id", 10L, Competition.CompetitionMode.CLUB_SESSION);
        when(competitionRepository.findByPublicIdAndDeletedAtIsNullForUpdate("public-id"))
                .thenReturn(Optional.of(competition));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.setAdminPassword("public-id", 10L, null, "12ab")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void setAdminPassword_rejectsAlreadySetPassword() {
        Competition competition = clubSessionCompetition(1L, "public-id", passwordEncoder.encode("1234"));
        when(competitionRepository.findByPublicIdAndDeletedAtIsNullForUpdate("public-id"))
                .thenReturn(Optional.of(competition));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.setAdminPassword("public-id", null, "creator-token", "5678")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void login_returnsTokenWhenPasswordMatches() {
        Competition competition = clubSessionCompetition(1L, "public-id", passwordEncoder.encode("1234"));
        when(competitionRepository.findByPublicIdAndDeletedAtIsNull("public-id")).thenReturn(Optional.of(competition));
        when(tokenService.createToken("public-id")).thenReturn("admin-token");

        assertEquals("admin-token", service.login("public-id", "1234"));
    }

    @Test
    void login_rejectsUnsetAdminPassword() {
        Competition competition = clubSessionCompetition(1L, "public-id", null);
        when(competitionRepository.findByPublicIdAndDeletedAtIsNull("public-id")).thenReturn(Optional.of(competition));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login("public-id", "1234")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void login_rejectsWrongPassword() {
        Competition competition = clubSessionCompetition(1L, "public-id", passwordEncoder.encode("1234"));
        when(competitionRepository.findByPublicIdAndDeletedAtIsNull("public-id")).thenReturn(Optional.of(competition));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.login("public-id", "5678")
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void login_rejectsDeletedCompetitionAsNotFound() {
        when(competitionRepository.findByPublicIdAndDeletedAtIsNull("public-id"))
                .thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> service.login("public-id", "1234")
        );
    }

    @Test
    void validateManagementAccess_rejectsOtherCompetitionToken() {
        Competition competition = ownedCompetition(1L, "public-id", 20L, Competition.CompetitionMode.CLUB_SESSION);
        when(tokenService.validateAndGetPublicId("admin-token")).thenReturn("other-public-id");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.validateManagementAccess(competition, null, "admin-token")
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void validateManagementAccess_allowsCompetitionOwnerWithoutToken() {
        Competition competition = ownedCompetition(
                1L,
                "public-id",
                10L,
                Competition.CompetitionMode.CLUB_SESSION
        );
        service.validateManagementAccess(competition, 10L, null);

        verifyNoInteractions(tokenService, clubAccessService);
    }

    @Test
    void validateManagementAccess_allowsLinkedClubAdminWithoutToken() {
        Competition competition = ownedCompetition(1L, "public-id", 20L, Competition.CompetitionMode.CLUB_SESSION);
        competition.connectClub(100L, LocalDateTime.now());
        when(clubAccessService.isOperator(100L, 10L)).thenReturn(true);

        service.validateManagementAccess(competition, 10L, null);

        verifyNoInteractions(tokenService);
    }

    @Test
    void validateManagementAccess_allowsValidTokenForNonMember() {
        Competition competition = ownedCompetition(1L, "public-id", 20L, Competition.CompetitionMode.CLUB_SESSION);
        when(tokenService.validateAndGetPublicId("admin-token")).thenReturn("public-id");

        service.validateManagementAccess(competition, null, "admin-token");
    }

    @Test
    void validateManagementAccess_allowsIdentityWhenStaleTokenIsPresent() {
        Competition competition = ownedCompetition(1L, "public-id", 10L, Competition.CompetitionMode.CLUB_SESSION);

        service.validateManagementAccess(competition, 10L, "stale-token");

        verifyNoInteractions(tokenService);
    }

    @Test
    void validateManagementAccess_rejectsMemberWithoutToken() {
        Competition competition = ownedCompetition(1L, "public-id", 20L, Competition.CompetitionMode.CLUB_SESSION);
        competition.connectClub(100L, LocalDateTime.now());
        when(clubAccessService.isOperator(100L, 10L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.validateManagementAccess(competition, 10L, null)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void clubCompetition_rejectsFormerCreatorAndToken() {
        Competition competition = ownedCompetition(1L, "public-id", 10L, Competition.CompetitionMode.FIXED_SCHEDULE);
        competition.connectClub(100L, LocalDateTime.now());
        when(clubAccessService.isOperator(100L, 10L)).thenReturn(false);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.validateManagementAccess(competition, 10L, "previous-creator-token"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(tokenService);
    }

    @Test
    void clubCompetition_rejectsPasswordLoginAndAnonymousToken() {
        Competition competition = ownedCompetition(1L, "public-id", 10L, Competition.CompetitionMode.FIXED_SCHEDULE);
        competition.connectClub(100L, LocalDateTime.now());
        competition.setAdminPasswordHash(passwordEncoder.encode("1234"));
        when(competitionRepository.findByPublicIdAndDeletedAtIsNull("public-id")).thenReturn(Optional.of(competition));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.login("public-id", "1234")).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> service.validateManagementAccess(competition, null, "previous-token")).getStatusCode());
        verifyNoInteractions(tokenService);
    }

    @Test
    void setAdminPassword_rejectsSecondSetup() {
        Competition competition = ownedCompetition(1L, "public-id", 10L, Competition.CompetitionMode.CLUB_SESSION);
        competition.setAdminPasswordHash(passwordEncoder.encode("1234"));
        when(competitionRepository.findByPublicIdAndDeletedAtIsNullForUpdate("public-id"))
                .thenReturn(Optional.of(competition));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.setAdminPassword("public-id", 10L, null, "5678")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

}
