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

/**
 * Manages single-use authentication challenges ({@code VERIFY_EMAIL}, {@code RESET_PASSWORD},
 * {@code LOGIN_OTP}) stored in PostgreSQL {@code auth_challenge}.
 *
 * <p>Called by {@link com.cinemaapp.cinema.service.AuthService} and
 * {@link PasswordResetEmailService}. Uses {@link AuthTokenService} to generate random OTPs/tokens
 * and store only HMAC-SHA256 digests in the database.
 *
 * <p>Concurrency &amp; security guarantees:
 * <ul>
 *   <li>Always locks the {@link Cinema} row BEFORE the {@link AuthChallenge} row to prevent deadlocks.</li>
 *   <li>Enforces single-use consumption so concurrent requests cannot redeem the same challenge twice.</li>
 *   <li>Persists failed verification attempts and blocks the challenge after 5 wrong tries.</li>
 *   <li>Invalidates older challenges of the same purpose when a replacement is issued.</li>
 * </ul>
 */
@Service
public class AuthChallengeService {

    /** Maximum incorrect attempts permitted before a challenge is permanently locked. */
    public static final int MAX_FAILED_ATTEMPTS = 5;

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

    /**
     * Temporary in-memory representation of a newly issued challenge returned to the email sender.
     * Overrides {@link #toString()} so raw secrets/OTPs are never accidentally logged.
     */
    public record IssuedChallenge(

            UUID challengeId,

            String email,

            String secret,

            Instant expiresAt

    ) {

        @Override
        public String toString() {

            return "IssuedChallenge[challengeId="
                    + challengeId
                    + ", expiresAt="
                    + expiresAt
                    + "]";
        }
    }

    /**
     * Outcome returned after verifying and consuming a challenge.
     */
    public record VerificationResult(

            boolean verified,

            Long cinemaId,

            long authVersion

    ) {
    }


    // ========================================
    // CREATE AUTHENTICATION CHALLENGE
    // ========================================

    /**
     * Issues a new single-use challenge for the given account and purpose, invalidating any
     * earlier unconsumed challenges of the same purpose inside the same transaction.
     *
     * @param cinemaId            owning cinema manager ID
     * @param expectedEmail       normalized email expected on the account
     * @param expectedAuthVersion {@code auth_version} expected before issuing the challenge
     * @param purpose             challenge purpose ({@code VERIFY_EMAIL}, {@code RESET_PASSWORD}, or {@code LOGIN_OTP})
     * @return temporary {@link IssuedChallenge} carrying the raw OTP/token for email delivery
     */
    @Transactional
    public IssuedChallenge issue(

            Long cinemaId,

            String expectedEmail,

            long expectedAuthVersion,

            AuthChallengePurpose purpose

    ) {

        // 1. Lock the cinema account first so concurrent auth state changes serialize safely.

        Cinema cinema = cinemaRepository
                .findByIdForUpdate(cinemaId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Cinema account not found"
                        )
                );


        // 2. Ensure the account email and authVersion did not change before the lock was acquired.

        if (!Objects.equals(
                expectedEmail,
                cinema.getEmail()
        ) || cinema.getAuthVersion() != expectedAuthVersion) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Authentication state has changed"
            );
        }


        // 3. Check whether this purpose is valid for the account's current verification status.

        if (!isPurposeAllowed(cinema, purpose)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Authentication challenge is not available"
            );
        }


        // 4. Calculate challenge expiration using the configured Cinema Clock.

        Instant now = clock.instant();

        Instant expiresAt = now.plus(
                purpose.getValidity()
        );


        // 5. Invalidate older unconsumed challenges of the same purpose so only the newest works.

        challengeRepository.invalidatePreviousChallenges(
                cinemaId,
                purpose,
                now
        );


        // 6. Generate challenge identifier and cryptographically random secret/OTP.

        UUID challengeId = UUID.randomUUID();

        String secret = tokenService.generateSecret(
                purpose
        );


        // 7. Hash the secret with HMAC-SHA256 bound to challengeId and purpose.

        String secretDigest = tokenService.digest(
                challengeId,
                purpose,
                secret
        );


        // 8. Build and persist the database entity (raw secret is never saved).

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

        challengeRepository.save(challenge);


        // 9. Return temporary delivery information (committed before external email call runs).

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

    /**
     * Validates a submitted OTP or URL token and consumes the challenge atomically.
     *
     * <p>Important transaction behavior: when the submitted secret is wrong, this method
     * increments {@code failedAttempts} and returns {@code verified=false} normally without
     * throwing, so Spring commits the failed-attempt increment to PostgreSQL!
     *
     * @param challengeId     UUID identifying the challenge
     * @param expectedPurpose expected challenge purpose
     * @param submittedSecret raw 6-digit OTP or 43-character token submitted by the client
     * @param onSuccess       callback executed inside the locked transaction only after verification succeeds
     * @return {@link VerificationResult} indicating success or rejection
     */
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


        // 1. Look up the owning cinemaId without locking so we can enforce consistent lock ordering.

        Long cinemaId = challengeRepository
                .findCinemaIdByChallengeId(challengeId)
                .orElse(null);

        if (cinemaId == null) {

            return rejected();
        }


        // 2. Lock the cinema account FIRST (matches issue() lock order to prevent deadlocks).

        Cinema cinema = cinemaRepository
                .findByIdForUpdate(cinemaId)
                .orElse(null);

        if (cinema == null) {

            return rejected();
        }


        // 3. Lock the challenge row SECOND so concurrent attempts cannot consume it twice.

        AuthChallenge challenge = challengeRepository
                .findByIdForUpdate(challengeId)
                .orElse(null);

        if (challenge == null) {

            return rejected();
        }


        Instant now = clock.instant();


        // 4. Verify purpose, account ownership, target email, authVersion, and account eligibility.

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


        // 5. Reject expired, already-consumed, or brute-force-locked challenges (5+ failures).

        if (challenge.isExpired(now) ||

                challenge.isConsumed() ||

                challenge.getFailedAttempts()
                        >= MAX_FAILED_ATTEMPTS) {

            return rejected();
        }


        // 6. Verify the secret using constant-time HMAC-SHA256 digest comparison.

        boolean secretMatches = tokenService.matches(

                challengeId,

                expectedPurpose,

                submittedSecret,

                challenge.getSecretDigest()
        );


        // 7. Record unsuccessful attempts and return without throwing so the counter persists.

        if (!secretMatches) {

            challenge.recordFailedAttempt();

            return rejected();
        }


        // 8. Mark the challenge consumed so it can never be replayed.

        challenge.consume(now);


        // 9. Execute the caller's authorized account update (e.g., verify email or reset password).

        onSuccess.accept(cinema);

        // Invalidate all remaining challenges after password reset so no older links/OTPs remain active.

        if (expectedPurpose == AuthChallengePurpose.RESET_PASSWORD) {

            challengeRepository.invalidateAllChallenges(

                    cinema.getId(),

                    now
            );
        }


        // 10. Return the verified account ID and updated authVersion.

        return new VerificationResult(

                true,

                cinema.getId(),

                cinema.getAuthVersion()
        );
    }

    /**
     * Marks all outstanding unconsumed challenges for a manager account as consumed
     * (used during server-side logout alongside incrementing {@code auth_version}).
     *
     * @param cinemaId owning manager ID
     * @return number of invalidated challenges
     */
    @Transactional
    public int invalidateAllForAccount(Long cinemaId) {
        if (cinemaId == null) {
            return 0;
        }
        return challengeRepository.invalidateAllChallenges(cinemaId, clock.instant());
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
