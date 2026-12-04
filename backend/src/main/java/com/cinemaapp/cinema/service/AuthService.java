package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.auth.AuthAuditLogger;
import com.cinemaapp.cinema.auth.AuthChallengeService;
import com.cinemaapp.cinema.auth.AuthEmailGatewayService;
import com.cinemaapp.cinema.auth.PasswordResetEmailService;

import com.cinemaapp.cinema.dto.*;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import com.cinemaapp.cinema.repository.CinemaRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

/**
 * Core authentication service handling manager registration, email verification,
 * password recovery/reset, two-step OTP login, and server-side logout.
 *
 * <p>Called by {@link com.cinemaapp.cinema.controller.AuthController}.
 * Coordinates {@link CinemaRepository}, {@link PasswordEncoder} (BCrypt),
 * {@link AuthChallengeService} (HMAC-SHA256 challenges), {@link AuthEmailGatewayService}
 * (n8n Gmail automation), {@link PasswordResetEmailService} (bounded async worker),
 * {@link JwtService}, and {@link AuthAuditLogger}.
 */
@Service
public class AuthService {

    private final CinemaRepository cinemaRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtService jwtService;

    private final Clock clock;

    private final AuthChallengeService challengeService;

    private final PasswordResetEmailService passwordResetEmailService;

    private final AuthEmailGatewayService emailGateway;

    private final AuthAuditLogger auditLogger;

    private final String frontendBaseUrl;

    private final byte[] enrollmentKey;

    private final String dummyPasswordHash;


    // ========================================
    // CONSTRUCTORS
    // ========================================

    /**
     * Backward-compatible constructor used in existing unit tests.
     */
    public AuthService(
            CinemaRepository cinemaRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthChallengeService challengeService,
            AuthEmailGatewayService emailGateway,
            PasswordResetEmailService passwordResetEmailService,
            Clock clock,
            String frontendBaseUrl,
            String enrollmentKey
    ) {
        this(
                cinemaRepository,
                passwordEncoder,
                jwtService,
                challengeService,
                emailGateway,
                passwordResetEmailService,
                clock,
                new AuthAuditLogger(),
                frontendBaseUrl,
                enrollmentKey
        );
    }

    /**
     * Primary Spring constructor injecting all authentication dependencies and validated settings.
     */
    @Autowired
    public AuthService(
            CinemaRepository cinemaRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthChallengeService challengeService,
            AuthEmailGatewayService emailGateway,
            PasswordResetEmailService passwordResetEmailService,
            Clock clock,
            AuthAuditLogger auditLogger,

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
        this.clock = clock;
        this.passwordResetEmailService =
                passwordResetEmailService;
        this.auditLogger = auditLogger;

        this.frontendBaseUrl =
                validateFrontendUrl(frontendBaseUrl);

        // Require a 256-bit (64 hex chars) enrollment key at startup so open public signup is prevented.
        if (enrollmentKey == null ||
                !enrollmentKey.matches("[0-9a-fA-F]{64}")) {

            throw new IllegalStateException(
                    "Invalid manager enrollment key"
            );
        }

        this.enrollmentKey = enrollmentKey.getBytes(
                StandardCharsets.UTF_8
        );

        // Dummy BCrypt hash ensures login timing stays uniform when an email does not exist.
        this.dummyPasswordHash =
                passwordEncoder.encode("dummy-authentication-password");
    }


    // ========================================
    // REGISTER MANAGER
    // ========================================

    /**
     * Registers a new unverified cinema manager account after verifying the enrollment key.
     *
     * <p>Intentionally NOT {@code @Transactional} across the email call: if saving the manager
     * succeeds and n8n/Gmail delivery fails afterward, the account stays saved (`emailVerified=false`)
     * and the service returns HTTP 503 telling the user to use Resend Verification instead of
     * re-registering.
     *
     * @param request               validated registration fields
     * @param suppliedEnrollmentKey secret value from {@code X-Cine-Enrollment-Key} header
     * @return public {@link CinemaResponse} without password or JWT
     */
    public CinemaResponse register(
            RegisterRequest request,
            String suppliedEnrollmentKey
    ) {

        auditLogger.registrationRequested();

        // 1. Authorize manager registration using constant-time key comparison.

        if (suppliedEnrollmentKey == null ||
                !MessageDigest.isEqual(

                        enrollmentKey,

                        suppliedEnrollmentKey.getBytes(
                                StandardCharsets.UTF_8
                        )

                )) {

            auditLogger.registrationRejected("invalid_enrollment_key");

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Manager registration is not authorized"
            );
        }


        // 2. Normalize email to lowercase so case variants cannot register duplicates.

        String email = normalizeEmail(
                request.getEmail()
        );


        // 3. Reject duplicate account registrations.

        if (cinemaRepository.existsByEmail(email)) {

            auditLogger.registrationRejected("duplicate_email");

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This email is already registered"
            );
        }


        // 4. Enforce BCrypt's 72-byte UTF-8 input limit to avoid silent password truncation.

        if (request.getPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            auditLogger.registrationRejected("password_too_long");

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }


        // 5. Build the unverified cinema account with BCrypt-hashed password and authVersion=0.

        Cinema cinema = new Cinema();

        cinema.setName(
                request.getName().trim()
        );

        cinema.setAddress(
                request.getAddress() == null || request.getAddress().isBlank()
                        ? null
                        : request.getAddress().trim()
        );

        cinema.setEmail(email);

        cinema.setPassword(
                passwordEncoder.encode(
                        request.getPassword()
                )
        );

        cinema.setEmailVerified(false);

        cinema.setAuthVersion(0L);


        // 6. Persist the account before creating and sending the verification challenge.

        Cinema savedCinema =
                cinemaRepository.save(cinema);

        auditLogger.registrationCompleted(savedCinema.getId());


        // 7. Create a single-use VERIFY_EMAIL challenge and send link via n8n Gmail.

        sendVerificationEmail(savedCinema, true);


        // 8. Return safe account information (no JWT is issued on registration).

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

    /**
     * Accepts a password recovery request and delegates email creation to a bounded background worker.
     *
     * <p>Always returns the same generic HTTP 202 message regardless of whether the email exists,
     * preventing account enumeration.
     */
    public AuthMessageResponse forgotPassword(
            ForgotPasswordRequest request
    ) {

        auditLogger.passwordRecoveryRequested();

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

    /**
     * Verifies a single-use {@code RESET_PASSWORD} challenge, updates the BCrypt password hash,
     * increments {@code authVersion} to revoke all old JWTs, and returns a message without a JWT.
     */
    public AuthMessageResponse resetPassword(
            ResetPasswordRequest request
    ) {

        // 1. Enforce BCrypt's 72-byte UTF-8 input limit.

        if (request.newPassword()

                .getBytes(StandardCharsets.UTF_8)

                .length > 72) {

            throw new ResponseStatusException(

                    HttpStatus.BAD_REQUEST,

                    "Password must not exceed 72 UTF-8 bytes"
            );
        }


        // 2. Verify and consume the password reset challenge atomically.

        AuthChallengeService.VerificationResult result =

                challengeService.consume(

                        request.challengeId(),

                        AuthChallengePurpose.RESET_PASSWORD,

                        request.token(),

                        cinema -> {

                            // 3. Hash the new password with BCrypt.

                            String newPasswordHash =
                                    passwordEncoder.encode(
                                            request.newPassword()
                                    );


                            // 4. Replace the existing password hash.

                            cinema.setPassword(
                                    newPasswordHash
                            );


                            // 5. Increment authVersion so every previously issued JWT becomes invalid.

                            cinema.setAuthVersion(

                                    cinema.getAuthVersion() + 1
                            );
                        }
                );


        // 6. Reject invalid, expired, consumed, or brute-force-locked reset links.

        if (!result.verified()) {

            auditLogger.passwordResetFailed();

            throw new ResponseStatusException(

                    HttpStatus.BAD_REQUEST,

                    "Invalid or expired password reset link"
            );
        }

        auditLogger.passwordResetCompleted(result.cinemaId());


        // 7. Return confirmation without auto-logging in or issuing a JWT.

        return new AuthMessageResponse(

                "Password reset successfully. " +
                        "Please sign in using your new password."
        );
    }


    // ========================================
    // VERIFY EMAIL
    // ========================================

    /**
     * Verifies a single-use {@code VERIFY_EMAIL} challenge submitted via POST and marks
     * {@code cinema.email_verified = true}.
     */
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


        // Challenge consumption transaction has already committed before this check.

        if (!result.verified()) {

            auditLogger.emailVerificationFailed();

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid or expired verification link"
            );
        }

        auditLogger.emailVerificationCompleted(result.cinemaId());

        return new AuthMessageResponse(
                "Email verified successfully"
        );
    }


    // ========================================
    // RESEND VERIFICATION EMAIL
    // ========================================

    /**
     * Validates manager credentials and sends a fresh verification email if the account is
     * still unverified (including pre-existing accounts created before email verification existed).
     */
    public AuthMessageResponse resendVerification(
            LoginRequest request
    ) {

        // Require valid account credentials so strangers cannot spam unverified managers.

        Cinema cinema = authenticate(
                request.getEmail(),
                request.getPassword()
        );


        // Only unverified accounts need a verification email; verified accounts still get a generic 200.

        if (!cinema.isEmailVerified()) {

            sendVerificationEmail(cinema, false);
        }

        return new AuthMessageResponse(
                "If verification is required, " +
                        "a verification email has been requested"
        );
    }


    // ========================================
    // LOGIN - STEP 1 (PASSWORD -> OTP CHALLENGE)
    // ========================================

    /**
     * Step 1 of manager login: checks email/password and verified status, issues a 6-digit
     * single-use {@code LOGIN_OTP} challenge, and sends it via n8n Gmail.
     *
     * <p>Never issues a JWT in this step.
     */
    public LoginChallengeResponse login(LoginRequest request) {

        // 1. Validate email and password using constant-time dummy fallback on unknown email.

        Cinema cinema = authenticate(

                request.getEmail(),

                request.getPassword()
        );


        // 2. Require verified email before issuing a login OTP challenge.

        if (!cinema.isEmailVerified()) {

            auditLogger.loginFailed("email_not_verified");

            throw new ResponseStatusException(

                    HttpStatus.FORBIDDEN,

                    "Please verify your email address"
            );
        }


        // 3. Generate and store a new OTP challenge (invalidating any older active OTP).

        AuthChallengeService.IssuedChallenge challenge =

                challengeService.issue(

                        cinema.getId(),

                        cinema.getEmail(),

                        cinema.getAuthVersion(),

                        AuthChallengePurpose.LOGIN_OTP
                );

        auditLogger.loginChallengeIssued(
                cinema.getId(),
                challenge.challengeId()
        );


        // 4. Read the configured OTP validity in minutes (5 minutes).

        int expiryMinutes = Math.toIntExact(

                AuthChallengePurpose.LOGIN_OTP

                        .getValidity()

                        .toMinutes()
        );


        // 5. Deliver the 6-digit OTP through n8n Gmail.

        emailGateway.send(

                AuthEmailGatewayService
                        .EmailType.LOGIN_OTP,

                challenge.email(),

                challenge.secret(),

                expiryMinutes
        );


        // 6. Compute remaining seconds until the OTP expires.

        long remainingSeconds = Math.max(

                0L,

                Duration.between(

                        clock.instant(),

                        challenge.expiresAt()

                ).toSeconds()
        );


        if (remainingSeconds == 0) {

            throw new ResponseStatusException(

                    HttpStatus.SERVICE_UNAVAILABLE,

                    "Verification code expired during delivery. " +
                            "Please sign in again."
            );
        }


        // 7. Return challenge metadata only — never a JWT.

        return new LoginChallengeResponse(

                "OTP_REQUIRED",

                challenge.challengeId(),

                challenge.expiresAt(),

                remainingSeconds
        );
    }

    // ========================================
    // LOGIN - STEP 2 (OTP -> JWT)
    // ========================================

    /**
     * Step 2 of manager login: validates the 6-digit OTP against the challenge ID, consumes
     * the challenge, and issues a signed JWT carrying {@code otp_verified=true} and {@code ver}.
     */
    public LoginResponse verifyOtp(VerifyOtpRequest request) {

        // 1. Validate and consume the OTP challenge atomically.

        AuthChallengeService.VerificationResult result =

                challengeService.consume(

                        request.challengeId(),

                        AuthChallengePurpose.LOGIN_OTP,

                        request.otp(),

                        cinema -> {
                            // No cinema account column changes are needed on login.
                        }
                );


        // 2. Reject invalid, expired, consumed, or 5-attempt-locked OTP challenges.

        if (!result.verified()) {

            auditLogger.otpVerificationFailed(request.challengeId());

            throw new ResponseStatusException(

                    HttpStatus.UNAUTHORIZED,

                    "Invalid or expired verification code"
            );
        }


        // 3. Issue a signed JWT only after OTP verification succeeded.

        String token = jwtService.generateToken(

                result.cinemaId(),

                result.authVersion()
        );

        auditLogger.loginCompleted(
                result.cinemaId(),
                request.challengeId()
        );


        // 4. Return the Bearer access token response.

        return new LoginResponse(

                token,

                "Bearer"
        );
    }

    // ========================================
    // LOGOUT (SERVER-SIDE SESSION REVOCATION)
    // ========================================

    /**
     * Revokes all active JWT sessions for the authenticated manager account by incrementing
     * {@code cinema.auth_version} and invalidating any pending authentication challenges.
     *
     * <p>Because JWTs are stateless and verified against {@code cinema.auth_version} in
     * {@link JwtService}, incrementing {@code auth_version} invalidates every active JWT for
     * this manager account across all browser tabs/devices, not only the current tab.
     *
     * @param cinemaId authenticated manager ID from {@code SecurityContext}
     * @return confirmation message
     */
    @Transactional
    public AuthMessageResponse logout(Long cinemaId) {

        Cinema cinema = cinemaRepository.findByIdForUpdate(cinemaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid authentication account"
                ));

        cinema.setAuthVersion(cinema.getAuthVersion() + 1);
        cinemaRepository.save(cinema);

        // Also invalidate any unconsumed challenges bound to the previous authVersion.
        challengeService.invalidateAllForAccount(cinema.getId());

        auditLogger.logout(cinemaId);

        return new AuthMessageResponse(
                "Signed out successfully. All active sessions for this manager account have been invalidated."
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

            auditLogger.loginFailed("password_too_long");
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

            auditLogger.loginFailed("invalid_credentials");
            throw invalidCredentials();
        }

        return cinema;
    }


    // ========================================
    // CREATE AND SEND VERIFICATION EMAIL
    // ========================================

    private void sendVerificationEmail(
            Cinema cinema,
            boolean isNewRegistration
    ) {

        AuthChallengeService.IssuedChallenge challenge =

                challengeService.issue(

                        cinema.getId(),

                        cinema.getEmail(),

                        cinema.getAuthVersion(),

                        AuthChallengePurpose.VERIFY_EMAIL
                );


        // Challenge transaction has committed before contacting n8n.
        // Verification secret stays in the URL hash fragment (#) so servers/referers do not log it.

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

            String message = isNewRegistration
                    ? "Account saved, but verification email delivery could not be confirmed. " +
                            "Please use resend verification."
                    : "Verification email delivery could not be confirmed. Please try again later.";

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    message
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
