package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.enums.AuthChallengePurpose;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuthTokenServiceTest {

    private final AuthTokenService tokenService =
            new AuthTokenService("ab".repeat(32));


    @Test
    void generatesSixDigitOtp() {

        String otp = tokenService.generateSecret(
                AuthChallengePurpose.LOGIN_OTP
        );

        assertTrue(
                otp.matches("[0-9]{6}")
        );
    }


    @Test
    void generatesUrlSafeToken() {

        String token = tokenService.generateSecret(
                AuthChallengePurpose.RESET_PASSWORD
        );

        assertTrue(
                token.matches("[A-Za-z0-9_-]{43}")
        );
    }


    @Test
    void acceptsCorrectOtp() {

        UUID id = UUID.randomUUID();

        String digest = tokenService.digest(
                id,
                AuthChallengePurpose.LOGIN_OTP,
                "123456"
        );

        assertTrue(
                tokenService.matches(
                        id,
                        AuthChallengePurpose.LOGIN_OTP,
                        "123456",
                        digest
                )
        );
    }


    @Test
    void rejectsIncorrectOtp() {

        UUID id = UUID.randomUUID();

        String digest = tokenService.digest(
                id,
                AuthChallengePurpose.LOGIN_OTP,
                "123456"
        );

        assertFalse(
                tokenService.matches(
                        id,
                        AuthChallengePurpose.LOGIN_OTP,
                        "999999",
                        digest
                )
        );
    }


    @Test
    void differentChallengesProduceDifferentDigests() {

        String firstDigest = tokenService.digest(
                UUID.randomUUID(),
                AuthChallengePurpose.LOGIN_OTP,
                "123456"
        );

        String secondDigest = tokenService.digest(
                UUID.randomUUID(),
                AuthChallengePurpose.LOGIN_OTP,
                "123456"
        );

        assertNotEquals(firstDigest, secondDigest);
    }


    @Test
    void differentPurposesProduceDifferentDigests() {

        UUID id = UUID.randomUUID();

        String firstDigest = tokenService.digest(
                id,
                AuthChallengePurpose.VERIFY_EMAIL,
                "test-secret"
        );

        String secondDigest = tokenService.digest(
                id,
                AuthChallengePurpose.RESET_PASSWORD,
                "test-secret"
        );

        assertNotEquals(firstDigest, secondDigest);
    }


    @Test
    void digestContains64HexCharacters() {

        String digest = tokenService.digest(
                UUID.randomUUID(),
                AuthChallengePurpose.LOGIN_OTP,
                "123456"
        );

        assertTrue(
                digest.matches("[0-9a-f]{64}")
        );
    }


    @Test
    void preservesLeadingZeros() {

        UUID id = UUID.randomUUID();

        String digest = tokenService.digest(
                id,
                AuthChallengePurpose.LOGIN_OTP,
                "000123"
        );

        assertTrue(
                tokenService.matches(
                        id,
                        AuthChallengePurpose.LOGIN_OTP,
                        "000123",
                        digest
                )
        );
    }
}