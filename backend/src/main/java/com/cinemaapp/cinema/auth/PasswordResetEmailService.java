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

@Service
public class PasswordResetEmailService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    PasswordResetEmailService.class
            );

    private final CinemaRepository cinemaRepository;

    private final AuthChallengeService challengeService;

    private final AuthEmailGatewayService emailGateway;


    // Bounded background worker.

    private final ThreadPoolExecutor executor =
            new ThreadPoolExecutor(

                    1,

                    2,

                    30,

                    TimeUnit.SECONDS,

                    new ArrayBlockingQueue<>(20),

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

            // 1. Find the manager account.

            Cinema cinema = cinemaRepository

                    .findByEmail(email)

                    .orElse(null);


            // 2. Only verified accounts can reset passwords.

            if (cinema == null ||
                    !cinema.isEmailVerified()) {

                return;
            }


            // 3. Create secure reset challenge.

            AuthChallengeService.IssuedChallenge challenge =

                    challengeService.issue(

                            cinema.getId(),

                            cinema.getEmail(),

                            cinema.getAuthVersion(),

                            AuthChallengePurpose.RESET_PASSWORD
                    );


            // 4. Build password reset link.

            String resetLink =

                    frontendBaseUrl

                            + "/reset-password"

                            + "#challengeId="

                            + challenge.challengeId()

                            + "&token="

                            + challenge.secret();


            // 5. Read the expiration policy.

            int expiryMinutes = Math.toIntExact(

                    AuthChallengePurpose.RESET_PASSWORD

                            .getValidity()

                            .toMinutes()
            );


            // 6. Send email through n8n.

            emailGateway.send(

                    AuthEmailGatewayService
                            .EmailType.RESET_PASSWORD,

                    challenge.email(),

                    resetLink,

                    expiryMinutes
            );

        } catch (RuntimeException exception) {

            // Do not log email addresses, tokens,
            // webhook secrets or exception payloads.

            logger.warn(

                    "Password recovery job failed ({})",

                    exception.getClass().getSimpleName()
            );
        }
    }


    // ========================================
    // CLEAN UP WHEN APPLICATION STOPS
    // ========================================

    @PreDestroy
    public void shutdown() {

        executor.shutdownNow();
    }
}