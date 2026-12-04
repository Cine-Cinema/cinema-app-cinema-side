package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.AuthChallenge;
import com.cinemaapp.cinema.enums.AuthChallengePurpose;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link AuthChallenge} records ({@code auth_challenge} table).
 *
 * <p>Supports pessimistic row locking during verification, invalidating older challenges when
 * a new challenge is issued or password is reset, and cleaning up old expired/consumed rows.
 */
public interface AuthChallengeRepository
        extends JpaRepository<AuthChallenge, UUID> {

    /**
     * Looks up the owning {@code cinemaId} without locking so {@link com.cinemaapp.cinema.auth.AuthChallengeService}
     * can lock the {@code Cinema} row first and prevent lock-order deadlocks.
     */
    @Query("""
        SELECT a.cinemaId
        FROM AuthChallenge a
        WHERE a.id = :id
        """)
    Optional<Long> findCinemaIdByChallengeId(
            @Param("id") UUID id
    );

    /**
     * Acquires a PostgreSQL {@code FOR UPDATE} lock on a single challenge row before validating
     * or incrementing its failed-attempt counter.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT a
        FROM AuthChallenge a
        WHERE a.id = :id
        """)
    Optional<AuthChallenge> findByIdForUpdate(
            @Param("id") UUID id
    );

    /**
     * Marks any previous unconsumed challenges for the same manager and purpose as consumed
     * so requesting a new code or link immediately invalidates older ones.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
        UPDATE AuthChallenge a
        SET a.consumedAt = :now
        WHERE a.cinemaId = :cinemaId
          AND a.purpose = :purpose
          AND a.consumedAt IS NULL
        """)
    int invalidatePreviousChallenges(
            @Param("cinemaId") Long cinemaId,
            @Param("purpose") AuthChallengePurpose purpose,
            @Param("now") Instant now
    );

    /**
     * Marks all unconsumed challenges for a manager account as consumed (used after a password reset
     * or server-side logout so stale OTPs or reset links cannot be used).
     */
    @Modifying(flushAutomatically = true)
    @Query("""
        UPDATE AuthChallenge a
        SET a.consumedAt = :now
        WHERE a.cinemaId = :cinemaId
          AND a.consumedAt IS NULL
        """)
    int invalidateAllChallenges(
            @Param("cinemaId") Long cinemaId,
            @Param("now") Instant now
    );

    /**
     * Safely deletes expired or already-consumed challenges older than the retention cutoff.
     *
     * <p>Active challenges ({@code consumedAt IS NULL AND expiresAt >= cutoff}) are never matched
     * because {@code cutoff} is always in the past (for example, 7 days before now).
     *
     * @param cutoff retention timestamp boundary (delete only rows expired or consumed before this instant)
     * @return number of deleted {@code auth_challenge} rows
     */
    @Modifying(flushAutomatically = true)
    @Query("""
        DELETE FROM AuthChallenge a
        WHERE (a.consumedAt IS NOT NULL AND a.consumedAt < :cutoff)
           OR (a.consumedAt IS NULL AND a.expiresAt < :cutoff)
        """)
    int deleteExpiredOrConsumedBefore(
            @Param("cutoff") Instant cutoff
    );
}
