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

@Service
public class AuthTokenService {

    private final SecureRandom secureRandom =
            new SecureRandom();

    private final SecretKeySpec hmacKey;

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

    // Generate the appropriate secret for each purpose.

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

    // Generate a secure 256-bit random token.

    private String generateToken() {

        byte[] bytes = new byte[32];

        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    // Generate a six-digit OTP.

    private String generateOtp() {

        int number = secureRandom.nextInt(1_000_000);

        return String.format(
                Locale.ROOT,
                "%06d",
                number
        );
    }

    // Generate the protected digest.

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

    // Compare the submitted secret with its stored digest.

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