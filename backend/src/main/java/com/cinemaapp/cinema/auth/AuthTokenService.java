package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.enums.AuthChallengePurpose;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Generates cryptographically random authentication secrets (6-digit OTPs and 256-bit URL tokens)
 * and computes/verifies HMAC-SHA256 digests so raw secrets are never saved in PostgreSQL.
 *
 * <p>Called by {@link AuthChallengeService} when issuing or verifying challenges.
 */
@Service
public class AuthTokenService {

    private final SecureRandom secureRandom =
            new SecureRandom();

    private final SecretKeySpec hmacKey;

    /**
     * Validates and loads the 256-bit (64 hexadecimal character) {@code AUTH_CHALLENGE_SECRET}
     * used to compute HMAC-SHA256 digests for all challenges.
     */
    public AuthTokenService(
            @Value("${app.auth.challenge.secret}")
            String secret
    ) {

        if (secret == null ||
                !secret.matches("[0-9a-fA-F]{64}")) {

            throw new IllegalStateException(
                    "Authentication challenge secret must contain " +
                            "64 hexadecimal characters"
            );
        }

        byte[] keyBytes = HexFormat.of()
                .parseHex(secret);

        this.hmacKey = new SecretKeySpec(
                keyBytes,
                "HmacSHA256"
        );
    }

    /**
     * Generates a purpose-appropriate secret:
     * 6-digit zero-padded numeric OTP for {@code LOGIN_OTP}, or 43-character URL-safe token
     * for {@code VERIFY_EMAIL} and {@code RESET_PASSWORD}.
     */
    public String generateSecret(
            AuthChallengePurpose purpose
    ) {

        return switch (purpose) {

            case VERIFY_EMAIL, RESET_PASSWORD ->
                    generateToken();

            case LOGIN_OTP ->
                    generateOtp();
        };
    }

    // Generate a 256-bit cryptographically random URL-safe token (43 Base64URL chars without padding).

    private String generateToken() {

        byte[] bytes = new byte[32];

        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    // Generate a 6-digit OTP using SecureRandom, preserving leading zeros (000000..999999).

    private String generateOtp() {

        int number = secureRandom.nextInt(1_000_000);

        return String.format(
                Locale.ROOT,
                "%06d",
                number
        );
    }

    /**
     * Computes an HMAC-SHA256 hex digest binding the secret to its {@code challengeId} and
     * {@code purpose} so a token from one challenge or purpose cannot be substituted into another.
     */
    public String digest(
            UUID challengeId,
            AuthChallengePurpose purpose,
            String secret
    ) {

        String input =
                challengeId.toString()
                        + ":" + purpose.name()
                        + ":" + secret;

        try {

            Mac mac = Mac.getInstance("HmacSHA256");

            mac.init(hmacKey);

            byte[] digestBytes = mac.doFinal(
                    input.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of()
                    .formatHex(digestBytes);

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Authentication digest generation failed",
                    exception
            );
        }
    }

    /**
     * Validates format and compares the submitted secret against {@code storedDigest}
     * in constant time using {@link MessageDigest#isEqual}.
     */
    public boolean matches(
            UUID challengeId,
            AuthChallengePurpose purpose,
            String submittedSecret,
            String storedDigest
    ) {

        if (submittedSecret == null ||
                storedDigest == null) {

            return false;
        }

        boolean validFormat = switch (purpose) {

            case LOGIN_OTP ->
                    submittedSecret.matches("[0-9]{6}");

            case VERIFY_EMAIL, RESET_PASSWORD ->
                    submittedSecret.matches("[A-Za-z0-9_-]{43}");
        };

        if (!validFormat) {

            return false;
        }

        String submittedDigest = digest(
                challengeId,
                purpose,
                submittedSecret
        );

        return MessageDigest.isEqual(

                submittedDigest.getBytes(
                        StandardCharsets.US_ASCII
                ),

                storedDigest.getBytes(
                        StandardCharsets.US_ASCII
                )
        );
    }
}
