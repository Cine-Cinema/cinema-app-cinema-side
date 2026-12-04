package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.auth.AuthAuditLogger;
import com.cinemaapp.cinema.auth.AuthChallengeService;
import com.cinemaapp.cinema.auth.AuthEmailGatewayService;
import com.cinemaapp.cinema.auth.PasswordResetEmailService;
import com.cinemaapp.cinema.dto.*;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Security and workflow unit tests for {@link AuthService} covering enrollment-key
 * registration, email delivery failure handling, email verification, resend verification,
 * unverified login blocking, forgot/reset password, and server-side logout.
 */
class AuthServiceSecurityTest {

    private static final String ENROLLMENT_KEY = "ab".repeat(32);

    private CinemaRepository cinemaRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthChallengeService challengeService;
    private AuthEmailGatewayService emailGateway;
    private PasswordResetEmailService passwordResetEmailService;
    private AuthAuditLogger auditLogger;
    private AuthService authService;

    private final Instant now = Instant.parse("2026-12-04T10:00:00Z");

    @BeforeEach
    void setUp() {
        cinemaRepository = mock(CinemaRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = mock(JwtService.class);
        challengeService = mock(AuthChallengeService.class);
        emailGateway = mock(AuthEmailGatewayService.class);
        passwordResetEmailService = mock(PasswordResetEmailService.class);
        auditLogger = mock(AuthAuditLogger.class);

        authService = new AuthService(
                cinemaRepository,
                passwordEncoder,
                jwtService,
                challengeService,
                emailGateway,
                passwordResetEmailService,
                Clock.fixed(now, ZoneOffset.UTC),
                auditLogger,
                "http://localhost:5173",
                ENROLLMENT_KEY
        );
    }

    @Test
    void registerRejectsMissingOrInvalidEnrollmentKey() {
        RegisterRequest req = validRegisterRequest();

        ResponseStatusException missing = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(req, null)
        );
        assertEquals(HttpStatus.FORBIDDEN, missing.getStatusCode());

        ResponseStatusException wrong = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(req, "cd".repeat(32))
        );
        assertEquals(HttpStatus.FORBIDDEN, wrong.getStatusCode());
        verify(cinemaRepository, never()).save(any());
    }

    @Test
    void registerHashesPasswordSavesUnverifiedAccountAndEmailsVerificationLink() {
        RegisterRequest req = validRegisterRequest();
        when(cinemaRepository.existsByEmail("manager@example.com")).thenReturn(false);
        when(cinemaRepository.save(any(Cinema.class))).thenAnswer(inv -> {
            Cinema c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 10L);
            return c;
        });

        UUID challengeId = UUID.randomUUID();
        String secret = "A".repeat(43);
        when(challengeService.issue(10L, "manager@example.com", 0L, AuthChallengePurpose.VERIFY_EMAIL))
                .thenReturn(new AuthChallengeService.IssuedChallenge(
                        challengeId, "manager@example.com", secret, now.plusSeconds(1800)
                ));

        CinemaResponse res = authService.register(req, ENROLLMENT_KEY);

        assertEquals(10L, res.getId());
        assertEquals("manager@example.com", res.getEmail());

        ArgumentCaptor<Cinema> savedCaptor = ArgumentCaptor.forClass(Cinema.class);
        verify(cinemaRepository).save(savedCaptor.capture());
        Cinema saved = savedCaptor.getValue();
        assertFalse(saved.isEmailVerified());
        assertEquals(0L, saved.getAuthVersion());
        assertNotEquals("StrongPass123!", saved.getPassword());
        assertTrue(passwordEncoder.matches("StrongPass123!", saved.getPassword()));

        verify(emailGateway).send(
                eq(AuthEmailGatewayService.EmailType.VERIFY_EMAIL),
                eq("manager@example.com"),
                eq("http://localhost:5173/verify-email#challengeId=" + challengeId + "&token=" + secret),
                eq(30)
        );
        verifyNoInteractions(jwtService);
    }

    @Test
    void registerReportsAccountSavedWhenEmailDeliveryFails() {
        RegisterRequest req = validRegisterRequest();
        when(cinemaRepository.existsByEmail("manager@example.com")).thenReturn(false);
        when(cinemaRepository.save(any(Cinema.class))).thenAnswer(inv -> {
            Cinema c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 11L);
            return c;
        });
        when(challengeService.issue(11L, "manager@example.com", 0L, AuthChallengePurpose.VERIFY_EMAIL))
                .thenReturn(new AuthChallengeService.IssuedChallenge(
                        UUID.randomUUID(), "manager@example.com", "B".repeat(43), now.plusSeconds(1800)
                ));
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email offline"))
                .when(emailGateway).send(any(), any(), any(), anyInt());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(req, ENROLLMENT_KEY)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Account saved"));
        assertTrue(ex.getReason().contains("resend verification"));
    }

    @Test
    void registerAndResetRejectPasswordsOver72Utf8Bytes() {
        RegisterRequest req = validRegisterRequest();
        // 37 two-byte UTF-8 characters = 74 bytes (> 72 byte BCrypt limit)
        req.setPassword("é".repeat(37));
        when(cinemaRepository.existsByEmail("manager@example.com")).thenReturn(false);

        ResponseStatusException regEx = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(req, ENROLLMENT_KEY)
        );
        assertEquals(HttpStatus.BAD_REQUEST, regEx.getStatusCode());

        ResetPasswordRequest resetReq = new ResetPasswordRequest(
                UUID.randomUUID(), "A".repeat(43), "é".repeat(37)
        );
        ResponseStatusException resetEx = assertThrows(
                ResponseStatusException.class,
                () -> authService.resetPassword(resetReq)
        );
        assertEquals(HttpStatus.BAD_REQUEST, resetEx.getStatusCode());
    }

    @Test
    void loginRejectsUnverifiedAccountWith403AndIssuesNoOtpOrJwt() {
        Cinema unverified = new Cinema();
        ReflectionTestUtils.setField(unverified, "id", 5L);
        unverified.setEmail("unverified@example.com");
        unverified.setPassword(passwordEncoder.encode("StrongPass123!"));
        unverified.setEmailVerified(false);

        when(cinemaRepository.findByEmail("unverified@example.com")).thenReturn(Optional.of(unverified));

        LoginRequest req = new LoginRequest();
        req.setEmail("unverified@example.com");
        req.setPassword("StrongPass123!");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(req)
        );
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(challengeService, emailGateway, jwtService);
    }

    @Test
    void resendVerificationSupportsUnverifiedAccountWithValidCredentialsOnly() {
        Cinema legacyUnverified = new Cinema();
        ReflectionTestUtils.setField(legacyUnverified, "id", 6L);
        legacyUnverified.setEmail("legacy@example.com");
        legacyUnverified.setPassword(passwordEncoder.encode("LegacyPass123!"));
        legacyUnverified.setEmailVerified(false);
        legacyUnverified.setAuthVersion(0L);

        when(cinemaRepository.findByEmail("legacy@example.com")).thenReturn(Optional.of(legacyUnverified));
        when(challengeService.issue(6L, "legacy@example.com", 0L, AuthChallengePurpose.VERIFY_EMAIL))
                .thenReturn(new AuthChallengeService.IssuedChallenge(
                        UUID.randomUUID(), "legacy@example.com", "C".repeat(43), now.plusSeconds(1800)
                ));

        LoginRequest good = new LoginRequest();
        good.setEmail("LEGACY@example.com");
        good.setPassword("LegacyPass123!");

        AuthMessageResponse res = authService.resendVerification(good);
        assertTrue(res.message().contains("verification email has been requested"));
        verify(emailGateway).send(eq(AuthEmailGatewayService.EmailType.VERIFY_EMAIL), eq("legacy@example.com"), anyString(), eq(30));

        LoginRequest bad = new LoginRequest();
        bad.setEmail("legacy@example.com");
        bad.setPassword("WrongPassword");
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> authService.resendVerification(bad)
        );
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void verifyEmailAndResetPasswordAndLogoutUpdateSecurityStateCorrectly() {
        // 1. Verify email sets emailVerified=true via callback
        UUID verifyId = UUID.randomUUID();
        Cinema c = new Cinema();
        ReflectionTestUtils.setField(c, "id", 7L);
        c.setEmail("mgr@example.com");
        c.setPassword(passwordEncoder.encode("OldPass123!"));
        c.setEmailVerified(false);
        c.setAuthVersion(0L);

        when(challengeService.consume(eq(verifyId), eq(AuthChallengePurpose.VERIFY_EMAIL), eq("D".repeat(43)), any()))
                .thenAnswer(inv -> {
                    Consumer<Cinema> cb = inv.getArgument(3);
                    cb.accept(c);
                    return new AuthChallengeService.VerificationResult(true, 7L, 0L);
                });

        AuthMessageResponse verifiedRes = authService.verifyEmail(new VerifyEmailRequest(verifyId, "D".repeat(43)));
        assertTrue(verifiedRes.message().contains("Email verified successfully"));
        assertTrue(c.isEmailVerified());

        // 2. Forgot password uses generic message regardless of account existence
        AuthMessageResponse forgotRes = authService.forgotPassword(new ForgotPasswordRequest("nobody@example.com"));
        assertTrue(forgotRes.message().contains("If an eligible account exists"));
        verify(passwordResetEmailService).request("nobody@example.com", "http://localhost:5173");

        // 3. Reset password hashes new password, increments authVersion, and returns no JWT
        UUID resetId = UUID.randomUUID();
        when(challengeService.consume(eq(resetId), eq(AuthChallengePurpose.RESET_PASSWORD), eq("E".repeat(43)), any()))
                .thenAnswer(inv -> {
                    Consumer<Cinema> cb = inv.getArgument(3);
                    cb.accept(c);
                    return new AuthChallengeService.VerificationResult(true, 7L, c.getAuthVersion());
                });

        AuthMessageResponse resetRes = authService.resetPassword(
                new ResetPasswordRequest(resetId, "E".repeat(43), "NewStrongPass123!")
        );
        assertTrue(resetRes.message().contains("Password reset successfully"));
        assertEquals(1L, c.getAuthVersion());
        assertTrue(passwordEncoder.matches("NewStrongPass123!", c.getPassword()));
        verifyNoInteractions(jwtService);

        // 4. Logout increments authVersion again and invalidates challenges
        when(cinemaRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(c));
        AuthMessageResponse logoutRes = authService.logout(7L);
        assertEquals(2L, c.getAuthVersion());
        assertTrue(logoutRes.message().contains("All active sessions"));
        verify(challengeService).invalidateAllForAccount(7L);
        verify(auditLogger).logout(7L);
    }

    private static RegisterRequest validRegisterRequest() {
        RegisterRequest req = new RegisterRequest();
        req.setName("Cine Cinema");
        req.setAddress("42 Galle Road");
        req.setEmail("Manager@Example.com");
        req.setPassword("StrongPass123!");
        return req;
    }
}
