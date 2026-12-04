package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.dto.CinemaResponse;
import com.cinemaapp.cinema.dto.UpdateCinemaProfileRequest;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.repository.CinemaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/**
 * Service responsible for reading and updating the authenticated cinema's profile details.
 *
 * <p>Called by {@link com.cinemaapp.cinema.controller.CinemaProfileController}.
 * Reads the cinema profile using {@code cinemaId} extracted from the validated JWT.
 * Direct login-email changes are blocked here because email addresses control email verification,
 * login OTP delivery, and password recovery challenges.
 */
@Service
public class CinemaProfileService {

    private final CinemaRepository cinemaRepository;

    public CinemaProfileService(CinemaRepository cinemaRepository) {
        this.cinemaRepository = cinemaRepository;
    }

    /**
     * Retrieves the profile of the currently authenticated cinema manager.
     *
     * <p>Uses a standard read-only lookup ({@code findById}) rather than a pessimistic write lock
     * because {@code GET /api/cinema/profile} does not modify database rows.
     *
     * @param cinemaId authenticated cinema ID extracted from the JWT
     * @return public cinema profile fields (without password hash)
     * @throws ResponseStatusException with HTTP 404 Not Found if the cinema ID does not exist
     */
    @Transactional(readOnly = true)
    public CinemaResponse getProfile(Long cinemaId) {

        Cinema cinema = cinemaRepository.findById(cinemaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cinema account not found"
                ));

        return toResponse(cinema);
    }

    /**
     * Updates the authenticated cinema's name and optional address inside a database transaction.
     *
     * <p>Rejects any attempt to change the manager's login email with HTTP 400 Bad Request,
     * because changing a verified sign-in email would require re-verification and challenge migration.
     *
     * @param cinemaId authenticated cinema ID extracted from the JWT
     * @param request  validated profile update payload
     * @return updated {@link CinemaResponse}
     * @throws ResponseStatusException with HTTP 404 if the account is missing, or 400 Bad Request
     *                                 if the submitted email differs from the account's current email
     */
    @Transactional
    public CinemaResponse updateProfile(
            Long cinemaId,
            UpdateCinemaProfileRequest request
    ) {

        // Lock the cinema row for update so concurrent profile/auth updates serialize cleanly.
        Cinema cinema = cinemaRepository.findByIdForUpdate(cinemaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cinema account not found"
                ));

        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Block direct login-email changes for security (email drives OTP and password reset).
        if (!email.equals(cinema.getEmail())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Login email cannot be changed directly"
            );
        }

        // Update allowed profile fields; convert blank addresses to null so empty strings aren't stored.
        cinema.setName(request.getName().trim());

        cinema.setAddress(
                request.getAddress() == null ||
                        request.getAddress().isBlank()
                        ? null
                        : request.getAddress().trim()
        );

        Cinema updatedCinema = cinemaRepository.save(cinema);

        return toResponse(updatedCinema);
    }

    /**
     * Maps a {@link Cinema} entity to {@link CinemaResponse}, ensuring the BCrypt password hash
     * is never exposed over the REST API.
     */
    private CinemaResponse toResponse(Cinema cinema) {

        return new CinemaResponse(
                cinema.getId(),
                cinema.getName(),
                cinema.getAddress(),
                cinema.getEmail()
        );
    }
}
