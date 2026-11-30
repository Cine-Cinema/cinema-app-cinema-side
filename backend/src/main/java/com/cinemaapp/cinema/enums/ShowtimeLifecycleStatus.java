package com.cinemaapp.cinema.enums;

/**
 * Showtime එකක කාලානුරූපී ජීවන චක්‍ර තත්ත්වය (Lifecycle Status) නිරූපණය කරන Enum එකයි.
 *
 * <p>මෙය {@code active} (manager විසින් පාලනය කරන booking availability flag) වලින් වෙනස් සංකල්පයකි:
 * <ul>
 *   <li>{@link #UPCOMING} — Showtime එක තවම ආරම්භ වී නැත ({@code currentTime < showStart}).</li>
 *   <li>{@link #IN_PROGRESS} — චිත්‍රපටය දැනට තිරගත වෙමින් පවතී ({@code showStart <= currentTime < showEnd}).</li>
 *   <li>{@link #COMPLETED} — චිත්‍රපටය අවසන් වී ඇත ({@code currentTime >= showEnd}).</li>
 * </ul>
 *
 * <p>මධ්‍යම රාත්‍රිය පසු කර අවසන් වන (midnight-crossing) showtimes සඳහාද {@code showStart + durationMinutes}
 * ලෙස නිවැරදිව {@code showEnd} ගණනය කරයි.
 */
public enum ShowtimeLifecycleStatus {
    UPCOMING,
    IN_PROGRESS,
    COMPLETED
}
