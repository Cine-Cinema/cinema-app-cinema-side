package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.entity.AuthChallenge;
import com.cinemaapp.cinema.entity.Cinema;

import com.cinemaapp.cinema.enums.AuthChallengePurpose;

import com.cinemaapp.cinema.repository.AuthChallengeRepository;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@Service
public class AuthChallengeService {

    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final AuthChallengeRepository challengeRepository;

    private final CinemaRepository cinemaRepository;

    private final AuthTokenService tokenService;

    private final Clock clock;

    public AuthChallengeService(
            AuthChallengeRepository challengeRepository,
            CinemaRepository cinemaRepository,
            AuthTokenService tokenService,
            Clock clock
    ) {

        this.challengeRepository = challengeRepository;

        this.cinemaRepository = cinemaRepository;

        this.tokenService = tokenService;

        this.clock = clock;
    }


    // ========================================
    // RESULT TYPES
    // ========================================

    public record IssuedChallenge(

            UUID challengeId,

            String email,

            String secret,

            Instant expiresAt

    ) {

        // Prevent accidentally printing sensitive values.

        @Override
        public String toString() {

            return "IssuedChallenge[challengeId="
                    + challengeId
                    + ", expiresAt="
                    + expiresAt
                    + "]";
        }
    }

    public record VerificationResult(

            boolean verified,

            Long cinemaId,

            long authVersion

    ) {
    }


    // ========================================
    // CREATE AUTHENTICATION CHALLENGE
    // ========================================

    @Transactional
    public IssuedChallenge issue(

            Long cinemaId,

            String expectedEmail,

            long expectedAuthVersion,

            AuthChallengePurpose purpose

    ) {

        // 1. Lock the cinema account.

        Cinema cinema = cinemaRepository
                .findByIdForUpdate(cinemaId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Cinema account not found"
                        )
                );


        // 2. Ensure the account state has not changed.

        if (!Objects.equals(
                expectedEmail,
                cinema.getEmail()
        ) || cinema.getAuthVersion() != expectedAuthVersion) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Authentication state has changed"
            );
        }


        // 3. Check whether this purpose is allowed.

        if (!isPurposeAllowed(cinema, purpose)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Authentication challenge is not available"
            );
        }


        // 4. Calculate expiration.

        Instant now = clock.instant();

        Instant expiresAt = now.plus(
                purpose.getValidity()
        );


        // 5. Invalidate older challenges.

        challengeRepository.invalidatePreviousChallenges(
                cinemaId,
                purpose,
                now
        );


        // 6. Generate challenge identifier and secret.

        UUID challengeId = UUID.randomUUID();

        String secret = tokenService.generateSecret(
                purpose
        );


        // 7. Generate the protected digest.

        String secretDigest = tokenService.digest(
                challengeId,
                purpose,
                secret
        );


        // 8. Create the database entity.

        AuthChallenge challenge = new AuthChallenge(

                challengeId,

                cinemaId,

                purpose,

                cinema.getEmail(),

                secretDigest,

                cinema.getAuthVersion(),

                now,

                expiresAt
        );


        // 9. Save the challenge.

        challengeRepository.save(challenge);


        // 10. Return temporary email delivery information.

        return new IssuedChallenge(

                challengeId,

                cinema.getEmail(),

                secret,

                expiresAt
        );
    }


    // ========================================
    // VERIFY AND CONSUME AUTH CHALLENGE
    // ========================================

    @Transactional
    public VerificationResult consume(

            UUID challengeId,

            AuthChallengePurpose expectedPurpose,

            String submittedSecret,

            Consumer<Cinema> onSuccess

    ) {

        Objects.requireNonNull(onSuccess);


        if (challengeId == null ||
                expectedPurpose == null) {

            return rejected();
        }


        // 1. Identify the cinema account.

        Long cinemaId = challengeRepository
                .findCinemaIdByChallengeId(challengeId)
                .orElse(null);

        if (cinemaId == null) {

            return rejected();
        }


        // 2. Lock the cinema account FIRST.

        Cinema cinema = cinemaRepository
                .findByIdForUpdate(cinemaId)
                .orElse(null);

        if (cinema == null) {

            return rejected();
        }


        // 3. Lock the challenge SECOND.

        AuthChallenge challenge = challengeRepository
                .findByIdForUpdate(challengeId)
                .orElse(null);

        if (challenge == null) {

            return rejected();
        }


        Instant now = clock.instant();


        // 4. Check challenge purpose and ownership.

        if (challenge.getPurpose() != expectedPurpose ||

                !Objects.equals(
                        challenge.getCinemaId(),
                        cinema.getId()
                ) ||

                !Objects.equals(
                        challenge.getTargetEmail(),
                        cinema.getEmail()
                ) ||

                challenge.getAuthVersion()
                        != cinema.getAuthVersion() ||

                !isPurposeAllowed(
                        cinema,
                        expectedPurpose
                )) {

            return rejected();
        }


        // 5. Reject expired, consumed or blocked challenges.

        if (challenge.isExpired(now) ||

                challenge.isConsumed() ||

                challenge.getFailedAttempts()
                        >= MAX_FAILED_ATTEMPTS) {

            return rejected();
        }


        // 6. Verify the secret.

        boolean secretMatches = tokenService.matches(

                challengeId,

                expectedPurpose,

                submittedSecret,

                challenge.getSecretDigest()
        );


        // 7. Record unsuccessful attempts.

        if (!secretMatches) {

            challenge.recordFailedAttempt();

            return rejected();
        }


        // 8. Consume the successful challenge.

        challenge.consume(now);


        // 9. Perform the authorized database action.

        onSuccess.accept(cinema);

        // Invalidate outstanding challenges after password reset.

        if (expectedPurpose == AuthChallengePurpose.RESET_PASSWORD) {

            challengeRepository.invalidateAllChallenges(

                    cinema.getId(),

                    now
            );
        }


        // 10. Return the successful verification result.

        return new VerificationResult(

                true,

                cinema.getId(),

                cinema.getAuthVersion()
        );
    }


    // ========================================
    // PURPOSE VALIDATION
    // ========================================

    private boolean isPurposeAllowed(

            Cinema cinema,

            AuthChallengePurpose purpose

    ) {

        return switch (purpose) {

            case VERIFY_EMAIL ->
                    !cinema.isEmailVerified();

            case RESET_PASSWORD, LOGIN_OTP ->
                    cinema.isEmailVerified();
        };
    }


    // ========================================
    // GENERIC REJECTION RESULT
    // ========================================

    private VerificationResult rejected() {

        return new VerificationResult(

                false,

                null,

                0L
        );
    }
}