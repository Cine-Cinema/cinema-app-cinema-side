package com.cinemaapp.cinema.enums;

/**
 * Cinema backend මඟින් කළමනාකරණය කරන reservation එකක තත්ත්වය (Lifecycle Status) නිරූපණය කරයි.
 *
 * <ul>
 *   <li>{@link #CONFIRMED} — ඉල්ලූ ආසන සාර්ථකව වෙන් කර ඇත (තවම ගෙවා නැත).</li>
 *   <li>{@link #REJECTED}  — Booking ඉල්ලීම ප්‍රතික්ෂේප විය (ආසන වෙන් කර නැත).</li>
 *   <li>{@link #PAID}      — Customer ගෙවීම සිදු කර ඇති බව Manager තහවුරු කර ඇත.</li>
 *   <li>{@link #CANCELLED} — ගෙවා නොතිබූ CONFIRMED booking එකක් අවලංගු කර ආසන නිදහස් කර ඇත.</li>
 * </ul>
 *
 * <p>Fan backend එක Kafka ප්‍රතිචාරය ලැබෙන තුරු තම local DB හි {@code PENDING} භාවිතා කළ හැක.
 */
public enum ReservationStatus {

    CONFIRMED,
    REJECTED,
    PAID,
    CANCELLED
}