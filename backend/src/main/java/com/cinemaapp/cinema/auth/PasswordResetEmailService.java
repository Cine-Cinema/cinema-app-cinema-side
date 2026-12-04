package com.cinemaapp.cinema.auth;

import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import com.cinemaapp.cinema.repository.CinemaRepository;

import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Processes password reset email requests asynchronously on a bounded background thread pool.
 *
 * <p>Called by {@link com.cinemaapp.cinema.service.AuthService#forgotPassword}.
 *
 * <p>Why a background worker is used here:
 * <ul>
 *   <li>Returns HTTP 202 immediately so attackers cannot measure timing differences between
 *       registered and unregistered email addresses.</li>
 *   <li>Bounds memory and CPU usage with a fixed queue ({@code capacity = 20}) and returns
 *       HTTP 503 if flooded beyond capacity.</li>
 *   <li>Does not expose email addresses, reset tokens, or internal URLs in logs on failure.</li>
 * </ul>
 */
@Service
public class PasswordResetEmailService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    PasswordResetEmailService.class
            );

    private final CinemaRepository cinemaRepository;

    private final AuthChallengeService challengeService;

    private final AuthEmailGatewayService emailGateway;


    // Bounded background worker prevents unbounded thread/memory growth during request spikes.
    // Core=1, Max=2, Queue=20: up to 22 active/queued jobs before AbortPolicy throws RejectedExecutionException.
    private final ThreadPoolExecutor executor =
            new ThreadPoolExecutor(

                    1,

                    2,

                    30,

                    TimeUnit.SECONDS,

                    new ArrayBlockingQueue<>(20),

                    Thread.ofPlatform().name("auth-reset-worker-", 0).factory(),

                    new ThreadPoolExecutor.AbortPolicy()
            );


    public PasswordResetEmailService(
            CinemaRepository cinemaRepository,
            AuthChallengeService challengeService,
            AuthEmailGatewayService emailGateway
    ) {

        this.cinemaRepository = cinemaRepository;

        this.challengeService = challengeService;

        this.emailGateway = emailGateway;
    }


    // ========================================
    // ACCEPT PASSWORD RECOVERY REQUEST
    // ========================================

    /**
     * Submits a password reset lookup and email delivery task to the bounded worker queue.
     *
     * @param normalizedEmail trimmed lowercase email address
     * @param frontendBaseUrl trusted frontend origin used to build the {@code /reset-password} URL
     * @throws ResponseStatusException with HTTP 503 if the bounded queue is full
     */
    public void request(
            String normalizedEmail,
            String frontendBaseUrl
    ) {

        try {

            executor.execute(() ->

                    process(
                            normalizedEmail,
                            frontendBaseUrl
                    )
            );

        } catch (RejectedExecutionException exception) {

            throw new ResponseStatusException(

                    HttpStatus.SERVICE_UNAVAILABLE,

                    "Password recovery is temporarily busy. " +
                            "Please try again later."
            );
        }
    }


    // ========================================
    // PROCESS REQUEST ON BACKGROUND THREAD
    // ========================================

    private void process(
            String email,
            String frontendBaseUrl
    ) {

        try {

            // 1. Find the manager account in PostgreSQL.

            Cinema cinema = cinemaRepository

                    .findByEmail(email)

                    .orElse(null);


            // 2. Only verified accounts are allowed to reset passwords; silently skip others.

            if (cinema == null ||
                    !cinema.isEmailVerified()) {

                return;
            }


            // 3. Create a single-use HMAC-SHA256 protected reset challenge.

            AuthChallengeService.IssuedChallenge challenge =

                    challengeService.issue(

                            cinema.getId(),

                            cinema.getEmail(),

                            cinema.getAuthVersion(),

                            AuthChallengePurpose.RESET_PASSWORD
                    );


            // 4. Put challengeId and secret inside the URL hash fragment (#) so servers and Referer headers do not see them.

            String resetLink =

                    frontendBaseUrl

                            + "/reset-password"

                            + "#challengeId="

                            + challenge.challengeId()

                            + "&token="

                            + challenge.secret();


            // 5. Read the configured reset link lifetime (15 minutes).

            int expiryMinutes = Math.toIntExact(

                    AuthChallengePurpose.RESET_PASSWORD

                            .getValidity()

                            .toMinutes()
            );


            // 6. Deliver the reset email through the n8n Gmail webhook.

            emailGateway.send(

                    AuthEmailGatewayService
                            .EmailType.RESET_PASSWORD,

                    challenge.email(),

                    resetLink,

                    expiryMinutes
            );

        } catch (RuntimeException exception) {

            // Never log email addresses, reset tokens, webhook secrets, or exception payloads.

            logger.warn(

                    "Password recovery job failed ({})",

                    exception.getClass().getSimpleName()
            );
        }
    }


    // ========================================
    // CLEAN UP WHEN APPLICATION STOPS
    // ========================================

    /**
     * Shuts down the background worker cleanly when Spring Boot stops, giving in-flight tasks
     * a brief 2-second grace window before interrupting pending HTTP calls.
     */
    @PreDestroy
    public void shutdown() {

        executor.shutdown();
        try {
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
