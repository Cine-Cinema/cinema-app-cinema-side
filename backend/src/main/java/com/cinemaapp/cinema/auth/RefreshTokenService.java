package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;
import com.cinemaapp.cinema.service.JwtService;
import com.cinemaapp.cinema.dto.LoginResponse;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final SecretKey signingKey;
    private final long expirationMs;

    private final CinemaRepository cinemaRepository;
    private final JwtService jwtService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public RefreshTokenService(

            @Value("${app.jwt.refresh-secret}")
            String secret,

            @Value("${app.jwt.refresh-expiration-ms}")
            long expirationMs,

            CinemaRepository cinemaRepository,
            JwtService jwtService,
            JdbcTemplate jdbc,
            Clock clock

    ) {

        this.signingKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(secret)
        );

        this.expirationMs = expirationMs;
        this.cinemaRepository = cinemaRepository;
        this.jwtService = jwtService;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record TokenPair(
            LoginResponse loginResponse,
            String refreshToken,
            Instant expiresAt
    ) {}

    private record Session(
            String tokenHash,
            long authVersion,
            Instant expiresAt
    ) {}

    // Generate a refresh JWT

    private String generateRefreshToken(
            Long cinemaId,
            UUID sessionId,
            long authVersion,
            Instant expiresAt
    ) {

        return Jwts.builder()

                .subject(cinemaId.toString())

                .id(UUID.randomUUID().toString())

                .claim("sid", sessionId.toString())

                .claim("ver", authVersion)

                .claim("token_type", "refresh")

                .issuedAt(Date.from(clock.instant()))

                .expiration(Date.from(expiresAt))

                .signWith(signingKey)

                .compact();
    }

    // SHA-256 hashing

    private String hash(String token) {

        try {

            byte[] digest = MessageDigest
                    .getInstance("SHA-256")
                    .digest(token.getBytes(
                            StandardCharsets.UTF_8
                    ));

            return HexFormat.of().formatHex(digest);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(exception);
        }
    }

    // Create a session after successful OTP login

    @Transactional
    public TokenPair issue(LoginResponse loginResponse) {

        Claims claims = jwtService.readSignedClaims(
                loginResponse.getAccessToken()
        );

        if (!Boolean.TRUE.equals(
                claims.get("otp_verified"))) {
            throw unauthorized();
        }

        Long cinemaId = Long.valueOf(claims.getSubject());

        long version = ((Number) claims.get("ver"))
                .longValue();

        Cinema cinema = cinemaRepository
                .findByIdForUpdate(cinemaId)
                .orElseThrow(this::unauthorized);

        if (!cinema.isEmailVerified()
                || cinema.getAuthVersion() != version) {

            throw unauthorized();
        }

        UUID sessionId = UUID.randomUUID();

        Instant now = clock.instant()
                .truncatedTo(ChronoUnit.SECONDS);

        Instant expiresAt = now.plusMillis(expirationMs);

        String refreshToken = generateRefreshToken(
                cinemaId,
                sessionId,
                version,
                expiresAt
        );

        jdbc.update("""
                INSERT INTO refresh_token_session
                (id, cinema_id, token_hash,
                 auth_version, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                sessionId,
                cinemaId,
                hash(refreshToken),
                version,
                Timestamp.from(now),
                Timestamp.from(expiresAt)
        );

        return new TokenPair(
                loginResponse,
                refreshToken,
                expiresAt
        );
    }

    // Validate and rotate the refresh JWT

    @Transactional
    public TokenPair refresh(String token) {

        if (token == null || token.isBlank()) {
            throw unauthorized();
        }

        Claims claims;
        Long cinemaId;
        UUID sessionId;
        long version;

        try {

            claims = Jwts.parser()

                    .verifyWith(signingKey)

                    .clock(() -> Date.from(clock.instant()))

                    .build()

                    .parseSignedClaims(token)

                    .getPayload();

            if (!"refresh".equals(
                    claims.get("token_type"))) {

                throw unauthorized();
            }

            cinemaId = Long.valueOf(claims.getSubject());

            sessionId = UUID.fromString(
                    claims.get("sid", String.class)
            );

            version = ((Number) claims.get("ver"))
                    .longValue();

        } catch (JwtException |
                 IllegalArgumentException |
                 NullPointerException |
                 ClassCastException exception) {

            throw unauthorized();
        }

        Cinema cinema = cinemaRepository
                .findByIdForUpdate(cinemaId)
                .orElseThrow(this::unauthorized);

        if (!cinema.isEmailVerified()
                || cinema.getAuthVersion() != version) {

            throw unauthorized();
        }

        List<Session> sessions = jdbc.query("""
                SELECT token_hash, auth_version, expires_at
                FROM refresh_token_session
                WHERE id = ? AND cinema_id = ?
                """,
                (rs, rowNum) -> new Session(
                        rs.getString("token_hash"),
                        rs.getLong("auth_version"),
                        rs.getTimestamp("expires_at")
                                .toInstant()
                ),
                sessionId,
                cinemaId
        );

        if (sessions.isEmpty()) {
            throw unauthorized();
        }

        Session session = sessions.getFirst();

        if (session.authVersion() != version
                || !session.expiresAt()
                .isAfter(clock.instant())) {

            throw unauthorized();
        }

        // Detect reuse of a previously rotated token

        if (!MessageDigest.isEqual(
                session.tokenHash()
                        .getBytes(StandardCharsets.UTF_8),

                hash(token)
                        .getBytes(StandardCharsets.UTF_8)
        )) {

            // Revoke all sessions for this account

            cinema.setAuthVersion(
                    cinema.getAuthVersion() + 1
            );

            cinemaRepository.save(cinema);

            jdbc.update("""
                    DELETE FROM refresh_token_session
                    WHERE cinema_id = ?
                    """, cinemaId);

            // Return normally so revocation is committed.
            // Controller will return HTTP 401.

            return null;
        }

        // Generate replacement refresh JWT

        String newRefreshToken = generateRefreshToken(
                cinemaId,
                sessionId,
                version,
                session.expiresAt()
        );

        jdbc.update("""
                UPDATE refresh_token_session
                SET token_hash = ?
                WHERE id = ?
                """,
                hash(newRefreshToken),
                sessionId
        );

        // Generate replacement access JWT

        String newAccessToken = jwtService.generateToken(
                cinemaId,
                version
        );

        return new TokenPair(

                new LoginResponse(
                        newAccessToken,
                        "Bearer"
                ),

                newRefreshToken,

                session.expiresAt()
        );
    }

    private ResponseStatusException unauthorized() {

        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid or expired refresh session"
        );
    }
}