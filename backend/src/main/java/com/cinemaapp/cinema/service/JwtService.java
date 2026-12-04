package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey signingKey;

    private final long expirationMs;

    private final CinemaRepository cinemaRepository;


    public JwtService(

            @Value("${app.jwt.secret}")
            String base64Secret,

            @Value("${app.jwt.expiration-ms}")
            long expirationMs,

            CinemaRepository cinemaRepository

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
    }


    // ========================================
    // GENERATE JWT
    // ========================================

    public String generateToken(
            Long cinemaId,
            long authVersion
    ) {

        Date issuedAt = new Date();

        Date expiration = new Date(
                issuedAt.getTime() + expirationMs
        );

        return Jwts.builder()

                .subject(String.valueOf(cinemaId))

                .claim("ver", authVersion)

                .issuedAt(issuedAt)

                .expiration(expiration)

                .signWith(signingKey)

                .compact();
    }


    // ========================================
    // VALIDATE JWT AND ACCOUNT STATE
    // ========================================

    public Long extractCinemaId(String token) {

        Claims claims = Jwts.parser()

                .verifyWith(signingKey)

                .build()

                .parseSignedClaims(token)

                .getPayload();


        Long cinemaId =
                Long.parseLong(claims.getSubject());


        // Reject legacy tokens without auth version.

        Object version = claims.get("ver");

        if (!(version instanceof Integer) &&
                !(version instanceof Long)) {

            throw new IllegalArgumentException(
                    "JWT authentication version missing"
            );
        }

        long tokenVersion =
                ((Number) version).longValue();


        // Read the current account state.

        Cinema cinema = cinemaRepository

                .findById(cinemaId)

                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid authentication account"
                        )
                );


        // Reject unverified accounts.

        if (!cinema.isEmailVerified()) {

            throw new IllegalArgumentException(
                    "Email is not verified"
            );
        }


        // Reject revoked tokens.

        if (cinema.getAuthVersion() != tokenVersion) {

            throw new IllegalArgumentException(
                    "JWT has been revoked"
            );
        }

        return cinemaId;
    }
}