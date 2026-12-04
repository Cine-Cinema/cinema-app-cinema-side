package com.cinemaapp.cinema.entity;

import com.cinemaapp.cinema.enums.AuthChallengePurpose;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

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

    public boolean isExpired(Instant now) {

        return !now.isBefore(expiresAt);
    }

    public boolean isConsumed() {

        return consumedAt != null;
    }

    public void consume(Instant now) {

        this.consumedAt = now;
    }

    public void recordFailedAttempt() {

        this.failedAttempts++;
    }
}