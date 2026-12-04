package com.cinemaapp.cinema.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Records structured security audit events for authentication workflows.
 *
 * <p>Called by {@link com.cinemaapp.cinema.service.AuthService} and {@link AuthRateLimiter}.
 *
 * <p>Security rule: this logger intentionally omits raw passwords, OTP codes, JWTs,
 * verification/reset tokens, enrollment keys, webhook secrets, and unnecessary personal data
 * (such as raw email addresses or IP strings) so log files cannot leak sensitive credentials.
 */
@Component
public class AuthAuditLogger {

    private static final Logger auditLog =
            LoggerFactory.getLogger("AUTH_AUDIT");

    /** Records that a manager registration attempt arrived at the service layer. */
    public void registrationRequested() {
        auditLog.info("AUTH_EVENT=REGISTRATION_REQUESTED");
    }

    /** Records that a new unverified manager account was saved. */
    public void registrationCompleted(Long cinemaId) {
        auditLog.info("AUTH_EVENT=REGISTRATION_COMPLETED cinemaId={}", cinemaId);
    }

    /** Records why a manager registration request was rejected without logging sensitive inputs. */
    public void registrationRejected(String reason) {
        auditLog.warn("AUTH_EVENT=REGISTRATION_REJECTED reason={}", reason);
    }

    /** Records successful account email verification. */
    public void emailVerificationCompleted(Long cinemaId) {
        auditLog.info("AUTH_EVENT=EMAIL_VERIFICATION_COMPLETED cinemaId={}", cinemaId);
    }

    /** Records a failed email verification attempt (invalid, expired, or consumed challenge). */
    public void emailVerificationFailed() {
        auditLog.warn("AUTH_EVENT=EMAIL_VERIFICATION_FAILED");
    }

    /** Records that password verification passed and a login OTP challenge was issued. */
    public void loginChallengeIssued(Long cinemaId, UUID challengeId) {
        auditLog.info(
                "AUTH_EVENT=LOGIN_CHALLENGE_ISSUED cinemaId={} challengeId={}",
                cinemaId,
                challengeId
        );
    }

    /** Records a rejected Step 1 login attempt without exposing credentials or email addresses. */
    public void loginFailed(String reason) {
        auditLog.warn("AUTH_EVENT=LOGIN_FAILED reason={}", reason);
    }

    /** Records a failed Step 2 OTP verification attempt without logging the submitted OTP. */
    public void otpVerificationFailed(UUID challengeId) {
        auditLog.warn("AUTH_EVENT=OTP_VERIFICATION_FAILED challengeId={}", challengeId);
    }

    /** Records successful Step 2 OTP verification and JWT issuance. */
    public void loginCompleted(Long cinemaId, UUID challengeId) {
        auditLog.info(
                "AUTH_EVENT=LOGIN_COMPLETED cinemaId={} challengeId={}",
                cinemaId,
                challengeId
        );
    }

    /** Records that a password recovery request was accepted for background processing. */
    public void passwordRecoveryRequested() {
        auditLog.info("AUTH_EVENT=PASSWORD_RECOVERY_REQUESTED");
    }

    /** Records that a password reset completed and all prior JWTs were revoked. */
    public void passwordResetCompleted(Long cinemaId) {
        auditLog.info("AUTH_EVENT=PASSWORD_RESET_COMPLETED cinemaId={}", cinemaId);
    }

    /** Records a failed password reset attempt without exposing tokens or passwords. */
    public void passwordResetFailed() {
        auditLog.warn("AUTH_EVENT=PASSWORD_RESET_FAILED");
    }

    /** Records that an authentication endpoint rate limit blocked a request. */
    public void rateLimitExceeded(String endpointAction, String scope) {
        auditLog.warn(
                "AUTH_EVENT=RATE_LIMIT_EXCEEDED action={} scope={}",
                endpointAction,
                scope
        );
    }

    /** Records a server-side manager logout that incremented {@code auth_version}. */
    public void logout(Long cinemaId) {
        auditLog.info("AUTH_EVENT=LOGOUT cinemaId={}", cinemaId);
    }
}
