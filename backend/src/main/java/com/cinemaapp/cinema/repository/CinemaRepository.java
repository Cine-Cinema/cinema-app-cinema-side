package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.Cinema;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link Cinema} accounts (PostgreSQL {@code cinema} table).
 *
 * <p>Includes standard CRUD methods ({@code save}, {@code findById}, {@code count}, etc.)
 * and email lookup queries for login and registration.
 */
public interface CinemaRepository extends JpaRepository<Cinema, Long> {

    /**
     * Derived query method that looks up a cinema account by its normalized email address.
     *
     * @param email lowercase cinema email address
     * @return an {@link Optional} containing the matching {@link Cinema}, or empty if not found
     */
    Optional<Cinema> findByEmail(String email);

    /**
     * Derived query method that checks whether an account with the given email already exists.
     *
     * @param email lowercase cinema email address
     * @return {@code true} if a cinema record already uses this email
     */
    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cinema c WHERE c.id = :id")
    Optional<Cinema> findByIdForUpdate(@Param("id") Long id);

    /**
     * Returns the email addresses of all verified cinema managers.
     * Used by the daily report automation to identify recipients.
     */
    @Query("""
    SELECT DISTINCT c.email
    FROM Cinema c
    WHERE c.emailVerified = true
    ORDER BY c.email
    """)
    List<String> findAllVerifiedManagerEmails();
}