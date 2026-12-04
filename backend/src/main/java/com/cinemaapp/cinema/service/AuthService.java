package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.auth.AuthChallengeService;
import com.cinemaapp.cinema.auth.AuthEmailGatewayService;

import com.cinemaapp.cinema.dto.*;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.cinemaapp.cinema.auth.PasswordResetEmailService;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

@Service
public class AuthService {

    private final CinemaRepository cinemaRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtService jwtService;

    private final AuthChallengeService challengeService;

    private final PasswordResetEmailService passwordResetEmailService;

    private final AuthEmailGatewayService emailGateway;

    private final String frontendBaseUrl;

    private final byte[] enrollmentKey;

    private final String dummyPasswordHash;


    // ========================================
    // CONSTRUCTOR
    // ========================================

    public AuthService(
            CinemaRepository cinemaRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthChallengeService challengeService,
            AuthEmailGatewayService emailGateway,
            PasswordResetEmailService passwordResetEmailService,

            @Value("${app.auth.frontend-base-url}")
            String frontendBaseUrl,

            @Value("${app.auth.manager-enrollment-key}")
            String enrollmentKey
    ) {

        this.cinemaRepository = cinemaRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.challengeService = challengeService;
        this.emailGateway = emailGateway;
        this.passwordResetEmailService =
                passwordResetEmailService;

        this.frontendBaseUrl =
                validateFrontendUrl(frontendBaseUrl);

        if (enrollmentKey == null ||
                !enrollmentKey.matches("[0-9a-fA-F]{64}")) {

            throw new IllegalStateException(
                    "Invalid manager enrollment key"
            );
        }

        this.enrollmentKey = enrollmentKey.getBytes(
                StandardCharsets.UTF_8
        );

        this.dummyPasswordHash =
                passwordEncoder.encode("dummy-authentication-password");
    }


    // ========================================
    // REGISTER MANAGER
    // ========================================

    public CinemaResponse register(
            RegisterRequest request,
            String suppliedEnrollmentKey
    ) {

        // 1. Authorize manager registration.

        if (suppliedEnrollmentKey == null ||
                !MessageDigest.isEqual(

                        enrollmentKey,

                        suppliedEnrollmentKey.getBytes(
                                StandardCharsets.UTF_8
                        )

                )) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Manager registration is not authorized"
            );
        }


        // 2. Normalize email.

        String email = normalizeEmail(
                request.getEmail()
        );


        // 3. Check duplicate account.

        if (cinemaRepository.existsByEmail(email)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This email is already registered"
            );
        }


        // 4. Validate BCrypt password length.

        if (request.getPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }


        // 5. Create cinema account.

        Cinema cinema = new Cinema();

        cinema.setName(
                request.getName().trim()
        );

        cinema.setAddress(
                request.getAddress()
        );

        cinema.setEmail(email);

        cinema.setPassword(
                passwordEncoder.encode(
                        request.getPassword()
                )
        );

        cinema.setEmailVerified(false);

        cinema.setAuthVersion(0L);


        // 6. Persist account.

        Cinema savedCinema =
                cinemaRepository.save(cinema);


        // 7. Create verification challenge and send email.

        sendVerificationEmail(savedCinema);


        // 8. Return safe account information.

        return new CinemaResponse(
                savedCinema.getId(),
                savedCinema.getName(),
                savedCinema.getAddress(),
                savedCinema.getEmail()
        );
    }

    // ========================================
// FORGOT PASSWORD
// ========================================

    public AuthMessageResponse forgotPassword(
            ForgotPasswordRequest request
    ) {

        String email = normalizeEmail(
                request.email()
        );


        passwordResetEmailService.request(

                email,

                frontendBaseUrl
        );


        return new AuthMessageResponse(

                "If an eligible account exists, " +
                        "password reset instructions will be sent."
        );
    }

    // ========================================
// RESET PASSWORD
// ========================================

    public AuthMessageResponse resetPassword(
            ResetPasswordRequest request
    ) {

        // 1. Validate BCrypt password byte length.

        if (request.newPassword()

                .getBytes(StandardCharsets.UTF_8)

                .length > 72) {

            throw new ResponseStatusException(

                    HttpStatus.BAD_REQUEST,

                    "Password must not exceed 72 UTF-8 bytes"
            );
        }


        // 2. Verify and consume the password reset challenge.

        AuthChallengeService.VerificationResult result =

                challengeService.consume(

                        request.challengeId(),

                        AuthChallengePurpose.RESET_PASSWORD,

                        request.token(),

                        cinema -> {

                            // 3. Hash the new password.

                            String newPasswordHash =
                                    passwordEncoder.encode(
                                            request.newPassword()
                                    );


                            // 4. Replace the existing password.

                            cinema.setPassword(
                                    newPasswordHash
                            );


                            // 5. Revoke previous JWT sessions.

                            cinema.setAuthVersion(

                                    cinema.getAuthVersion() + 1
                            );
                        }
                );


        // 6. Reject invalid or expired reset tokens.

        if (!result.verified()) {

            throw new ResponseStatusException(

                    HttpStatus.BAD_REQUEST,

                    "Invalid or expired password reset link"
            );
        }


        // 7. Return success without generating a JWT.

        return new AuthMessageResponse(

                "Password reset successfully. " +
                        "Please sign in using your new password."
        );
    }


    // ========================================
    // VERIFY EMAIL
    // ========================================

    public AuthMessageResponse verifyEmail(
            VerifyEmailRequest request
    ) {

        AuthChallengeService.VerificationResult result =

                challengeService.consume(

                        request.challengeId(),

                        AuthChallengePurpose.VERIFY_EMAIL,

                        request.token(),

                        cinema ->
                                cinema.setEmailVerified(true)
                );


        // Transaction has completed before this check.

        if (!result.verified()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid or expired verification link"
            );
        }

        return new AuthMessageResponse(
                "Email verified successfully"
        );
    }


    // ========================================
    // RESEND VERIFICATION EMAIL
    // ========================================

    public AuthMessageResponse resendVerification(
            LoginRequest request
    ) {

        // Require valid account credentials.

        Cinema cinema = authenticate(
                request.getEmail(),
                request.getPassword()
        );


        // Only unverified accounts need another email.

        if (!cinema.isEmailVerified()) {

            sendVerificationEmail(cinema);
        }

        return new AuthMessageResponse(
                "If verification is required, " +
                        "a verification email has been requested"
        );
    }


    // ========================================
    // LOGIN
    // ========================================

    public LoginResponse login(LoginRequest request) {

        // 1. Validate email and password.

        Cinema cinema = authenticate(
                request.getEmail(),
                request.getPassword()
        );


        // 2. Require verified email.

        if (!cinema.isEmailVerified()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Please verify your email address"
            );
        }


        // 3. Generate JWT.
        // We will replace this with OTP in Lesson 7.

        String token = jwtService.generateToken(
                cinema.getId(),
                cinema.getAuthVersion()
        );

        return new LoginResponse(
                token,
                "Bearer"
        );
    }


    // ========================================
    // VALIDATE EMAIL AND PASSWORD
    // ========================================

    private Cinema authenticate(
            String email,
            String password
    ) {

        String normalizedEmail =
                normalizeEmail(email);

        if (password.getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            throw invalidCredentials();
        }

        Cinema cinema = cinemaRepository
                .findByEmail(normalizedEmail)
                .orElse(null);

        String storedHash = cinema == null
                ? dummyPasswordHash
                : cinema.getPassword();

        boolean passwordMatches =
                passwordEncoder.matches(
                        password,
                        storedHash
                );

        if (cinema == null || !passwordMatches) {

            throw invalidCredentials();
        }

        return cinema;
    }


    // ========================================
    // CREATE AND SEND VERIFICATION EMAIL
    // ========================================

    private void sendVerificationEmail(Cinema cinema) {

        AuthChallengeService.IssuedChallenge challenge =

                challengeService.issue(

                        cinema.getId(),

                        cinema.getEmail(),

                        cinema.getAuthVersion(),

                        AuthChallengePurpose.VERIFY_EMAIL
                );


        // Challenge transaction has committed.


        String verificationLink =

                frontendBaseUrl

                        + "/verify-email"

                        + "#challengeId="

                        + challenge.challengeId()

                        + "&token="

                        + challenge.secret();


        int expiryMinutes = Math.toIntExact(

                AuthChallengePurpose.VERIFY_EMAIL
                        .getValidity()
                        .toMinutes()
        );


        try {

            emailGateway.send(

                    AuthEmailGatewayService
                            .EmailType.VERIFY_EMAIL,

                    challenge.email(),

                    verificationLink,

                    expiryMinutes
            );

        } catch (ResponseStatusException exception) {

            throw new ResponseStatusException(

                    HttpStatus.SERVICE_UNAVAILABLE,

                    "Account saved, but verification email " +
                            "delivery could not be confirmed. " +
                            "Please use resend verification."
            );
        }
    }


    // ========================================
    // HELPER METHODS
    // ========================================

    private String normalizeEmail(String email) {

        return email.trim()
                .toLowerCase(Locale.ROOT);
    }


    private ResponseStatusException invalidCredentials() {

        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email or password"
        );
    }


    private static String validateFrontendUrl(String value) {

        URI uri = URI.create(value.trim());

        String scheme = uri.getScheme();

        boolean https = "https".equalsIgnoreCase(scheme);

        boolean localHttp =
                "http".equalsIgnoreCase(scheme) &&
                        ("localhost".equalsIgnoreCase(uri.getHost()) ||
                                "127.0.0.1".equals(uri.getHost()));

        if ((!https && !localHttp) ||
                uri.getHost() == null ||
                uri.getUserInfo() != null ||
                uri.getQuery() != null ||
                uri.getFragment() != null ||
                !(uri.getPath().isEmpty() ||
                        uri.getPath().equals("/"))) {

            throw new IllegalStateException(
                    "Invalid authentication frontend base URL"
            );
        }

        return uri.toString()
                .replaceFirst("/$", "");
    }
}