package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link JwtService} covering OTP-verified claim generation,
 * legacy pre-OTP token rejection, expiration checks, {@code auth_version} revocation
 * after password reset or logout, unverified accounts, and deleted accounts.
 */
class JwtServiceTest {

    private CinemaRepository cinemaRepository;

    private JwtService jwtService;

    private Cinema cinema;

    private String testSecret;

    private final Instant fixedNow = Instant.parse("2026-12-04T10:00:00Z");


    @BeforeEach
    void setUp() {

        cinemaRepository =
                mock(CinemaRepository.class);

        testSecret = Base64
                .getEncoder()
                .encodeToString(new byte[32]);

        jwtService = new JwtService(
                testSecret,
                3_600_000L,
                cinemaRepository,
                Clock.fixed(fixedNow, ZoneOffset.UTC)
        );

        cinema = new Cinema();
        cinema.setEmailVerified(true);
        cinema.setAuthVersion(0L);

        when(cinemaRepository.findById(1L))
                .thenReturn(Optional.of(cinema));
    }

    @Test
    void rejectsLegacyJwtWithoutOtpVerification() {

        Date now = Date.from(fixedNow);

        String legacyToken = Jwts.builder()
                .subject("1")
                .claim("ver", 0L)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(Keys.hmacShaKeyFor(new byte[32]))
                .compact();

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.extractCinemaId(legacyToken)
        );
    }

    @Test
    void rejectsJwtWithoutAuthVersionClaim() {

        Date now = Date.from(fixedNow);

        String tokenWithoutVer = Jwts.builder()
                .subject("1")
                .claim("otp_verified", true)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(Keys.hmacShaKeyFor(new byte[32]))
                .compact();

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.extractCinemaId(tokenWithoutVer)
        );
    }

    @Test
    void generatedJwtContainsOtpVerifiedClaim() {

        String token =
                jwtService.generateToken(1L, 0L);

        Object otpVerified = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(new byte[32]))
                .clock(() -> Date.from(fixedNow))
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get("otp_verified");

        assertEquals(true, otpVerified);
    }


    @Test
    void acceptsJwtWithMatchingAuthVersion() {

        String token =
                jwtService.generateToken(1L, 0L);

        assertEquals(
                1L,
                jwtService.extractCinemaId(token)
        );
    }

    @Test
    void rejectsExpiredJwt() {

        String token =
                jwtService.generateToken(1L, 0L);

        // Advance clock past the 1-hour expiration window.
        JwtService laterJwtService = new JwtService(
                testSecret,
                3_600_000L,
                cinemaRepository,
                Clock.fixed(fixedNow.plusSeconds(3601), ZoneOffset.UTC)
        );

        assertThrows(
                ExpiredJwtException.class,
                () -> laterJwtService.extractCinemaId(token)
        );
    }


    @Test
    void rejectsJwtAfterPasswordResetOrLogout() {

        String oldToken =
                jwtService.generateToken(1L, 0L);

        // Simulate password reset or server-side logout incrementing auth_version.
        cinema.setAuthVersion(1L);

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.extractCinemaId(oldToken)
        );
    }


    @Test
    void acceptsNewJwtAfterPasswordReset() {

        cinema.setAuthVersion(1L);

        String newToken =
                jwtService.generateToken(1L, 1L);

        assertEquals(
                1L,
                jwtService.extractCinemaId(newToken)
        );
    }


    @Test
    void rejectsUnverifiedAccount() {

        String token =
                jwtService.generateToken(1L, 0L);

        cinema.setEmailVerified(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.extractCinemaId(token)
        );
    }


    @Test
    void rejectsDeletedAccount() {

        String token =
                jwtService.generateToken(1L, 0L);

        when(cinemaRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.extractCinemaId(token)
        );
    }
}
