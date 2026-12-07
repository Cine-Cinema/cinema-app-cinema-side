package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;

/**
 * Service responsible for generating and validating JWT Bearer tokens for Cinema Managers.
 *
 * <p>Called by {@link AuthService} only after Step 2 OTP verification succeeds, and by
 * {@link com.cinemaapp.cinema.config.JwtAuthenticationFilter} on every protected HTTP request.
 *
 * <p>Security guarantees enforced during validation:
 * <ul>
 *   <li>Validates HS256 cryptographic signature and token expiration timestamp.</li>
 *   <li>Requires {@code otp_verified=true} so legacy pre-OTP tokens are rejected.</li>
 *   <li>Requires {@code ver} to match the database {@code cinema.auth_version} so password resets
 *       and server-side logouts immediately revoke previously issued tokens.</li>
 *   <li>Requires {@code cinema.email_verified=true} and confirms the account still exists.</li>
 * </ul>
 */
@Service
public class JwtService {

    private final SecretKey signingKey;

    private final long expirationMs;

    private final CinemaRepository cinemaRepository;

    private final Clock clock;

    /**
     * Backward-compatible constructor used in unit tests that do not supply a custom {@link Clock}.
     */
    public JwtService(
            String base64Secret,
            long expirationMs,
            CinemaRepository cinemaRepository
    ) {
        this(base64Secret, expirationMs, cinemaRepository, Clock.systemUTC());
    }

    /**
     * Primary Spring constructor injecting JWT signing configuration, repository, and shared {@link Clock}.
     */
    @Autowired
    public JwtService(

            @Value("${app.jwt.secret}")
            String base64Secret,

            @Value("${app.jwt.expiration-ms}")
            long expirationMs,

            CinemaRepository cinemaRepository,

            Clock clock

    ) {

        byte[] keyBytes =
                Decoders.BASE64.decode(base64Secret);

        if (keyBytes.length < 32) {

            throw new IllegalArgumentException(
                    "JWT secret must contain at least 32 bytes"
            );
        }

        this.signingKey =
                Keys.hmacShaKeyFor(keyBytes);

        this.expirationMs = expirationMs;

        this.cinemaRepository = cinemaRepository;

        this.clock = clock;
    }


    // ========================================
    // GENERATE JWT
    // ========================================

    /**
     * Generates a signed JWT for an OTP-verified cinema manager account.
     *
     * <p>Includes {@code otp_verified=true} and {@code ver=authVersion} claims so
     * {@link #extractCinemaId(String)} can reject legacy or revoked tokens.
     *
     * @param cinemaId    primary key of the authenticated {@link Cinema}
     * @param authVersion current {@code cinema.auth_version} persisted in PostgreSQL
     * @return compact signed JWT string
     */
    public String generateToken(
            Long cinemaId,
            long authVersion
    ) {

        Instant now = clock.instant();

        Date issuedAt = Date.from(now);

        Date expiration = Date.from(
                now.plusMillis(expirationMs)
        );

        return Jwts.builder()

                .subject(String.valueOf(cinemaId))

                .claim("ver", authVersion)

                .claim("otp_verified", true)

                .issuedAt(issuedAt)

                .expiration(expiration)

                .signWith(signingKey)

                .compact();
    }


    // ========================================
    // VALIDATE JWT AND ACCOUNT STATE
    // ========================================

    /**
     * Validates a compact JWT and verifies that the underlying manager account is still eligible.
     *
     * @param token raw JWT string (without the {@code "Bearer "} prefix)
     * @return authenticated {@code cinemaId} from the JWT subject
     * @throws io.jsonwebtoken.JwtException if signature or expiration validation fails
     * @throws IllegalArgumentException     if required security claims fail or the account is invalid/revoked
     */
    public Long extractCinemaId(String token) {

        // Verify signature and expiration against the configured application clock.
        Claims claims = readSignedClaims(token);


        Long cinemaId =
                Long.parseLong(claims.getSubject());


        // Reject tokens issued before login OTP verification existed or without otp_verified=true.

        if (!Boolean.TRUE.equals(claims.get("otp_verified"))) {

            throw new IllegalArgumentException(
                    "JWT OTP verification claim missing"
            );
        }


        // Reject legacy tokens without an integer auth version claim.

        Object version = claims.get("ver");

        if (!(version instanceof Integer) &&
                !(version instanceof Long)) {

            throw new IllegalArgumentException(
                    "JWT authentication version missing"
            );
        }

        long tokenVersion =
                ((Number) version).longValue();


        // Read the current account state from PostgreSQL so revocations take effect immediately.

        Cinema cinema = cinemaRepository

                .findById(cinemaId)

                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid authentication account"
                        )
                );


        // Reject accounts whose email address is not verified.

        if (!cinema.isEmailVerified()) {

            throw new IllegalArgumentException(
                    "Email is not verified"
            );
        }


        // Reject tokens revoked by a password reset or server-side logout (authVersion changed).

        if (cinema.getAuthVersion() != tokenVersion) {

            throw new IllegalArgumentException(
                    "JWT has been revoked"
            );
        }

        return cinemaId;
    }

    public Claims readSignedClaims(String token) {

        return Jwts.parser()

                .verifyWith(signingKey)

                .clock(() -> Date.from(clock.instant()))

                .build()

                .parseSignedClaims(token)

                .getPayload();
    }
}
