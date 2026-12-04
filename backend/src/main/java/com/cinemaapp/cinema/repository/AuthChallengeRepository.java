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

public interface AuthChallengeRepository
        extends JpaRepository<AuthChallenge, UUID> {

    @Query("""
        SELECT a.cinemaId
        FROM AuthChallenge a
        WHERE a.id = :id
        """)
    Optional<Long> findCinemaIdByChallengeId(
            @Param("id") UUID id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT a
        FROM AuthChallenge a
        WHERE a.id = :id
        """)
    Optional<AuthChallenge> findByIdForUpdate(
            @Param("id") UUID id
    );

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
}