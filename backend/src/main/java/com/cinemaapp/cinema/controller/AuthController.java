package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.auth.AuthRateLimiter;
import com.cinemaapp.cinema.dto.*;
import com.cinemaapp.cinema.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * REST controller exposing all cinema manager authentication endpoints under {@code /api/auth}.
 *
 * <p>Public endpoints (permitted in {@link com.cinemaapp.cinema.config.SecurityConfig}):
 * {@code /register}, {@code /verify-email}, {@code /resend-verification}, {@code /forgot-password},
 * {@code /reset-password}, {@code /login} (Step 1), and {@code /verify-otp} (Step 2).
 *
 * <p>Protected endpoint (requires a valid Manager JWT): {@code POST /api/auth/logout}.
 * Every public endpoint enforces rate limiting via {@link AuthRateLimiter} before delegating
 * business logic to {@link AuthService}.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    private final AuthRateLimiter authRateLimiter;


    public AuthController(
            AuthService authService,
            AuthRateLimiter authRateLimiter
    ) {

        this.authService = authService;

        this.authRateLimiter = authRateLimiter;
    }


    // ========================================
    // REGISTER
    // ========================================

    /**
     * Registers a new unverified manager account after validating the {@code X-Cine-Enrollment-Key}
     * header and sends an email verification link via n8n Gmail.
     */
    @PostMapping("/register")
    public ResponseEntity<CinemaResponse> register(

            @Valid @RequestBody RegisterRequest request,

            @RequestHeader(
                    value = "X-Cine-Enrollment-Key",
                    required = false
            )
            String enrollmentKey,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkRegistration(
                httpRequest.getRemoteAddr()
        );

        CinemaResponse response =
                authService.register(
                        request,
                        enrollmentKey
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // ========================================
    // FORGOT PASSWORD
    // ========================================

    /**
     * Accepts a password recovery request and returns HTTP 202 Accepted with a generic message
     * so attackers cannot determine whether an email is registered.
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<AuthMessageResponse> forgotPassword(

            @Valid @RequestBody ForgotPasswordRequest request,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkForgotPassword(

                request.email(),

                httpRequest.getRemoteAddr()
        );


        AuthMessageResponse response =
                authService.forgotPassword(request);


        return ResponseEntity

                .accepted()

                .body(response);
    }

    // ========================================
    // RESET PASSWORD
    // ========================================

    /**
     * Consumes a single-use password reset token, updates the manager password hash, and
     * increments {@code auth_version} to revoke older JWTs.
     */
    @PostMapping("/reset-password")
    public ResponseEntity<AuthMessageResponse> resetPassword(

            @Valid @RequestBody ResetPasswordRequest request,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkResetPassword(

                httpRequest.getRemoteAddr()
        );


        return ResponseEntity.ok(

                authService.resetPassword(request)
        );
    }


    // ========================================
    // VERIFY EMAIL
    // ========================================

    /**
     * Consumes a single-use email verification token via POST (never GET) and marks the
     * account email as verified.
     */
    @PostMapping("/verify-email")
    public ResponseEntity<AuthMessageResponse> verifyEmail(

            @Valid @RequestBody VerifyEmailRequest request,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkVerifyEmail(
                httpRequest.getRemoteAddr()
        );

        return ResponseEntity.ok(
                authService.verifyEmail(request)
        );
    }


    // ========================================
    // RESEND VERIFICATION EMAIL
    // ========================================

    /**
     * Re-sends a verification email after validating the manager's email and password.
     */
    @PostMapping("/resend-verification")
    public ResponseEntity<AuthMessageResponse>
    resendVerification(

            @Valid @RequestBody LoginRequest request,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkResendVerification(
                request.getEmail(),
                httpRequest.getRemoteAddr()
        );

        return ResponseEntity.ok(
                authService.resendVerification(request)
        );
    }


    // ========================================
    // LOGIN - STEP 1 (PASSWORD -> OTP CHALLENGE)
    // ========================================

    /**
     * Validates manager email/password and verified status, then issues a 6-digit login OTP
     * challenge without returning a JWT.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginChallengeResponse> login(

            @Valid @RequestBody LoginRequest request,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkLogin(

                request.getEmail(),

                httpRequest.getRemoteAddr()
        );


        return ResponseEntity.ok(

                authService.login(request)
        );
    }


    // ========================================
    // LOGIN - STEP 2 (OTP -> JWT)
    // ========================================

    /**
     * Verifies the 6-digit OTP against the issued challenge and returns a signed JWT Bearer token.
     */
    @PostMapping("/verify-otp")
    public ResponseEntity<LoginResponse> verifyOtp(

            @Valid @RequestBody VerifyOtpRequest request,

            HttpServletRequest httpRequest

    ) {

        authRateLimiter.checkVerifyOtp(

                httpRequest.getRemoteAddr()
        );


        return ResponseEntity.ok(

                authService.verifyOtp(request)
        );
    }

    // ========================================
    // LOGOUT (AUTHENTICATED)
    // ========================================

    /**
     * Revokes all active JWT sessions for the signed-in manager account by incrementing
     * {@code auth_version} on the server. Requires a valid Bearer JWT.
     */
    @PostMapping("/logout")
    public ResponseEntity<AuthMessageResponse> logout(
            @AuthenticationPrincipal Long cinemaId
    ) {
        if (cinemaId == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return ResponseEntity.ok(authService.logout(cinemaId));
    }

}
