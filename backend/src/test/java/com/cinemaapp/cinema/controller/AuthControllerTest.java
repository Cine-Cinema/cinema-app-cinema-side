package com.cinemaapp.cinema.controller;

import com.cinemaapp.cinema.auth.AuthRateLimiter;
import com.cinemaapp.cinema.config.SecurityConfig;
import com.cinemaapp.cinema.dto.*;
import com.cinemaapp.cinema.exception.ApiErrorResponseWriter;
import com.cinemaapp.cinema.service.AuthService;
import com.cinemaapp.cinema.service.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.cinemaapp.cinema.auth.RefreshTokenService;

/**
 * Sliced MVC + Security tests for {@link AuthController} verifying public vs protected routes,
 * enrollment key header forwarding, Step 1 challenge vs Step 2 JWT issuance, validation,
 * rate limiting, and authenticated server-side logout.
 */
@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, ApiErrorResponseWriter.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private AuthRateLimiter authRateLimiter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @Test
    void registerPassesEnrollmentKeyHeaderAndReturns201WithoutJwt() throws Exception {
        given(authService.register(any(RegisterRequest.class), eq("secret-key")))
                .willReturn(new CinemaResponse(1L, "Cine Cinema", "Colombo", "mgr@example.com"));

        mockMvc.perform(post("/api/auth/register")
                        .header("X-Cine-Enrollment-Key", "secret-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cine Cinema",
                                  "address": "Colombo",
                                  "email": "mgr@example.com",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("mgr@example.com"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void step1LoginReturnsOtpChallengeWithoutJwt() throws Exception {
        UUID challengeId = UUID.randomUUID();
        given(authService.login(any(LoginRequest.class)))
                .willReturn(new LoginChallengeResponse(
                        "OTP_REQUIRED",
                        challengeId,
                        Instant.parse("2026-12-04T10:05:00Z"),
                        300L
                ));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mgr@example.com",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OTP_REQUIRED"))
                .andExpect(jsonPath("$.challengeId").value(challengeId.toString()))
                .andExpect(jsonPath("$.expiresInSeconds").value(300))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void step2VerifyOtpRejectsMalformedOtpAndIssuesJwtOnSuccess() throws Exception {
        UUID challengeId = UUID.randomUUID();

        // Malformed OTP ("12A") rejected by @Pattern validation before calling service
        mockMvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "otp": "12A"
                                }
                                """.formatted(challengeId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.otp").exists());

        given(authService.verifyOtp(any(VerifyOtpRequest.class)))
                .willReturn(new LoginResponse("signed-jwt", "Bearer"));

        given(refreshTokenService.issue(any(LoginResponse.class)))
                .willReturn(
                        new RefreshTokenService.TokenPair(
                                new LoginResponse(
                                        "signed-jwt",
                                        "Bearer"
                                ),
                                "sample-refresh-token",
                                Instant.now().plusSeconds(604800)
                        )
                );

        mockMvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "otp": "048291"
                                }
                                """.formatted(challengeId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("signed-jwt"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void verifyEmailResendForgotAndResetEndpointsReturnExpectedStatuses() throws Exception {
        UUID challengeId = UUID.randomUUID();
        String validToken = "A".repeat(43);

        given(authService.verifyEmail(any(VerifyEmailRequest.class)))
                .willReturn(new AuthMessageResponse("Email verified successfully"));
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "token": "%s"
                                }
                                """.formatted(challengeId, validToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Email verified successfully"));

        given(authService.resendVerification(any(LoginRequest.class)))
                .willReturn(new AuthMessageResponse("If verification is required, a verification email has been requested"));
        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mgr@example.com",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk());

        given(authService.forgotPassword(any(ForgotPasswordRequest.class)))
                .willReturn(new AuthMessageResponse("If an eligible account exists, password reset instructions will be sent."));
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"mgr@example.com\"}"))
                .andExpect(status().isAccepted());

        given(authService.resetPassword(any(ResetPasswordRequest.class)))
                .willReturn(new AuthMessageResponse("Password reset successfully. Please sign in using your new password."));
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "token": "%s",
                                  "newPassword": "NewStrongPassword123!"
                                }
                                """.formatted(challengeId, validToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void loginReturns429WhenRateLimited() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many login requests"))
                .when(authRateLimiter).checkLogin(eq("mgr@example.com"), any());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mgr@example.com",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void logoutRequiresJwtAndRevokesSessionsWhenAuthenticated() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());

        given(jwtService.extractCinemaId("valid-jwt")).willReturn(1L);
        given(authService.logout(1L))
                .willReturn(new AuthMessageResponse("Signed out successfully. All active sessions for this manager account have been invalidated."));

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer valid-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Signed out successfully. All active sessions for this manager account have been invalidated."
                ));
    }
}
