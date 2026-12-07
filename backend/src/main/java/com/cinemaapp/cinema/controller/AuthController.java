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

import com.cinemaapp.cinema.auth.RefreshTokenService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.time.Instant;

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

    private final RefreshTokenService refreshTokenService;

    @Value("${app.auth.refresh-cookie-secure:true}")
    private boolean secureCookie;

    private final AuthService authService;

    private final AuthRateLimiter authRateLimiter;


    public AuthController(

            AuthService authService,

            AuthRateLimiter authRateLimiter,

            RefreshTokenService refreshTokenService

    ) {

        this.authService = authService;

        this.authRateLimiter = authRateLimiter;

        this.refreshTokenService = refreshTokenService;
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

        // Existing OTP verification

        LoginResponse loginResponse =
                authService.verifyOtp(request);

        // Create refresh session after successful OTP

        RefreshTokenService.TokenPair tokens =
                refreshTokenService.issue(loginResponse);

        return ResponseEntity.ok()

                .header(
                        HttpHeaders.SET_COOKIE,

                        refreshCookie(
                                tokens.refreshToken(),
                                tokens.expiresAt()
                        ).toString()
                )

                .header(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                )

                .body(tokens.loginResponse());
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

        AuthMessageResponse response =
                authService.logout(cinemaId);

        ResponseCookie deletedCookie = ResponseCookie

                .from("cine_refresh_token", "")

                .httpOnly(true)

                .secure(secureCookie)

                .sameSite("Strict")

                .path("/api/auth")

                .maxAge(0)

                .build();

        return ResponseEntity.ok()

                .header(
                        HttpHeaders.SET_COOKIE,
                        deletedCookie.toString()
                )

                .body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(

            @CookieValue(
                    value = "cine_refresh_token",
                    required = false
            )
            String refreshToken,

            @RequestHeader("X-Cine-Refresh")
            String refreshHeader,

            HttpServletRequest request

    ) {

        if (!"1".equals(refreshHeader)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Invalid refresh request"
            );
        }

        authRateLimiter.checkRefresh(
                request.getRemoteAddr()
        );

        RefreshTokenService.TokenPair tokens =
                refreshTokenService.refresh(refreshToken);

        if (tokens == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Refresh token reuse detected"
            );
        }

        return ResponseEntity.ok()

                .header(
                        HttpHeaders.SET_COOKIE,

                        refreshCookie(
                                tokens.refreshToken(),
                                tokens.expiresAt()
                        ).toString()
                )

                .header(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                )

                .body(tokens.loginResponse());
    }

    private ResponseCookie refreshCookie(
            String token,
            Instant expiresAt
    ) {

        Duration remaining = Duration.between(
                Instant.now(),
                expiresAt
        );

        return ResponseCookie

                .from("cine_refresh_token", token)

                .httpOnly(true)

                .secure(secureCookie)

                .sameSite("Strict")

                .path("/api/auth")

                .maxAge(
                        Math.max(0, remaining.getSeconds())
                )

                .build();
    }

}
