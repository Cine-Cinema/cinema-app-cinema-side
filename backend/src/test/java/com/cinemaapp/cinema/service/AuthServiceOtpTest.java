package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.auth.AuthChallengeService;
import com.cinemaapp.cinema.auth.AuthEmailGatewayService;
import com.cinemaapp.cinema.auth.PasswordResetEmailService;
import com.cinemaapp.cinema.dto.LoginRequest;
import com.cinemaapp.cinema.dto.LoginChallengeResponse;
import com.cinemaapp.cinema.dto.LoginResponse;
import com.cinemaapp.cinema.dto.VerifyOtpRequest;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceOtpTest {

    private CinemaRepository cinemaRepository;

    private PasswordEncoder passwordEncoder;

    private JwtService jwtService;

    private AuthChallengeService challengeService;

    private AuthEmailGatewayService emailGateway;

    private AuthService authService;

    private final Instant now =
            Instant.parse("2026-12-04T09:00:00Z");


    @BeforeEach
    void setUp() {

        cinemaRepository = mock(CinemaRepository.class);

        passwordEncoder = mock(PasswordEncoder.class);

        jwtService = mock(JwtService.class);

        challengeService = mock(AuthChallengeService.class);

        emailGateway = mock(AuthEmailGatewayService.class);

        PasswordResetEmailService resetEmailService =
                mock(PasswordResetEmailService.class);


        authService = new AuthService(

                cinemaRepository,

                passwordEncoder,

                jwtService,

                challengeService,

                emailGateway,

                resetEmailService,

                Clock.fixed(now, ZoneOffset.UTC),

                "http://localhost:5173",

                "ab".repeat(32)
        );
    }


    @Test
    void passwordLoginDoesNotGenerateJwt() {

        Cinema cinema = mock(Cinema.class);

        when(cinema.getId()).thenReturn(1L);

        when(cinema.getEmail())
                .thenReturn("manager@example.com");

        when(cinema.getPassword())
                .thenReturn("stored-test-hash");

        when(cinema.isEmailVerified())
                .thenReturn(true);

        when(cinema.getAuthVersion())
                .thenReturn(0L);


        when(cinemaRepository.findByEmail(
                "manager@example.com"
        )).thenReturn(Optional.of(cinema));


        when(passwordEncoder.matches(
                "TestPassword123",
                "stored-test-hash"
        )).thenReturn(true);


        UUID challengeId = UUID.randomUUID();


        when(challengeService.issue(

                1L,

                "manager@example.com",

                0L,

                AuthChallengePurpose.LOGIN_OTP

        )).thenReturn(

                new AuthChallengeService.IssuedChallenge(

                        challengeId,

                        "manager@example.com",

                        "123456",

                        now.plusSeconds(300)
                )
        );


        LoginRequest request = new LoginRequest();

        request.setEmail("manager@example.com");

        request.setPassword("TestPassword123");


        LoginChallengeResponse response =
                authService.login(request);


        assertEquals(
                "OTP_REQUIRED",
                response.status()
        );

        assertEquals(
                challengeId,
                response.challengeId()
        );

        assertEquals(
                300L,
                response.expiresInSeconds()
        );


        verify(emailGateway).send(

                AuthEmailGatewayService.EmailType.LOGIN_OTP,

                "manager@example.com",

                "123456",

                5
        );


        verifyNoInteractions(jwtService);
    }


    @Test
    void successfulOtpVerificationGeneratesJwt() {

        UUID challengeId = UUID.randomUUID();


        when(challengeService.consume(

                eq(challengeId),

                eq(AuthChallengePurpose.LOGIN_OTP),

                eq("123456"),

                any()

        )).thenReturn(

                new AuthChallengeService.VerificationResult(

                        true,

                        1L,

                        0L
                )
        );


        when(jwtService.generateToken(1L, 0L))

                .thenReturn("test-jwt");


        LoginResponse response =
                authService.verifyOtp(

                        new VerifyOtpRequest(
                                challengeId,
                                "123456"
                        )
                );


        assertEquals(
                "test-jwt",
                response.getAccessToken()
        );

        verify(jwtService)
                .generateToken(1L, 0L);
    }


    @Test
    void invalidOtpDoesNotGenerateJwt() {

        UUID challengeId = UUID.randomUUID();


        when(challengeService.consume(

                eq(challengeId),

                eq(AuthChallengePurpose.LOGIN_OTP),

                eq("999999"),

                any()

        )).thenReturn(

                new AuthChallengeService.VerificationResult(

                        false,

                        null,

                        0L
                )
        );


        assertThrows(

                ResponseStatusException.class,

                () -> authService.verifyOtp(

                        new VerifyOtpRequest(

                                challengeId,

                                "999999"
                        )
                )
        );


        verifyNoInteractions(jwtService);
    }
}