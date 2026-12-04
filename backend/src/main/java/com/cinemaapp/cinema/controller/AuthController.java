package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.auth.AuthRateLimiter;
import com.cinemaapp.cinema.dto.*;
import com.cinemaapp.cinema.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    // LOGIN - STEP 1
    // ========================================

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
// LOGIN - STEP 2
// ========================================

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

}