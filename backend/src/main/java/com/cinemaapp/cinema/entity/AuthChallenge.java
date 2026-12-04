package com.cinemaapp.cinema.entity;

import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity for the {@code auth_challenge} table storing single-use authentication challenges
 * ({@code VERIFY_EMAIL}, {@code RESET_PASSWORD}, and {@code LOGIN_OTP}).
 *
 * <p>Never stores raw OTPs or raw URL tokens — only the HMAC-SHA256 hex digest in
 * {@code secret_digest}. Bound to the target account's {@code target_email} and
 * {@code auth_version} so password resets or logouts immediately invalidate older challenges.
 */
@Entity
@Table(name = "auth_challenge")
public class AuthChallenge {

    @Id
    private UUID id;

    @Column(name = "cinema_id", nullable = false)
    private Long cinemaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AuthChallengePurpose purpose;

    @Column(name = "target_email", nullable = false, length = 100)
    private String targetEmail;

    @Column(name = "secret_digest", nullable = false, length = 64)
    private String secretDigest;

    @Column(name = "auth_version", nullable = false)
    private long authVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    protected AuthChallenge() {
    }

    public AuthChallenge(
            UUID id,
            Long cinemaId,
            AuthChallengePurpose purpose,
            String targetEmail,
            String secretDigest,
            long authVersion,
            Instant createdAt,
            Instant expiresAt
    ) {
        this.id = id;
        this.cinemaId = cinemaId;
        this.purpose = purpose;
        this.targetEmail = targetEmail;
        this.secretDigest = secretDigest;
        this.authVersion = authVersion;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.failedAttempts = 0;
    }

    public UUID getId() {
        return id;
    }

    public Long getCinemaId() {
        return cinemaId;
    }

    public AuthChallengePurpose getPurpose() {
        return purpose;
    }

    public String getTargetEmail() {
        return targetEmail;
    }

    public String getSecretDigest() {
        return secretDigest;
    }

    public long getAuthVersion() {
        return authVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    /** Returns {@code true} once {@code now} reaches or passes {@code expiresAt}. */
    public boolean isExpired(Instant now) {

        return !now.isBefore(expiresAt);
    }

    /** Returns {@code true} if this challenge was already used or invalidated. */
    public boolean isConsumed() {

        return consumedAt != null;
    }

    /** Marks the challenge as consumed at {@code now} so it cannot be reused. */
    public void consume(Instant now) {

        this.consumedAt = now;
    }

    /** Increments the persistent failed-verification attempt counter. */
    public void recordFailedAttempt() {

        this.failedAttempts++;
    }
}
