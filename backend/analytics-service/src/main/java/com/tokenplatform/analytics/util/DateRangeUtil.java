package com.tokenplatform.analytics.util;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Utility for validating and normalising date ranges used in analytics queries.
 */
public final class DateRangeUtil {

    public static final int MAX_RANGE_DAYS = 365;

    private DateRangeUtil() {}

    /**
     * Validate that start is before or equal to end, and that the range does not
     * exceed {@link #MAX_RANGE_DAYS}.
     *
     * @throws IllegalArgumentException on invalid range
     */
    public static void validate(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) {
            throw new IllegalArgumentException(
                    "Start date " + start + " must not be after end date " + end);
        }
        long days = ChronoUnit.DAYS.between(start, end);
        if (days > MAX_RANGE_DAYS) {
            throw new IllegalArgumentException(
                    "Date range of " + days + " days exceeds the maximum of " + MAX_RANGE_DAYS);
        }
    }

    /**
     * Return a start date for a named period shorthand.
     *
     * @param period "7d" | "30d" | "90d" | "365d"
     */
    public static LocalDate startDateForPeriod(String period) {
        return switch (period.toLowerCase()) {
            case "7d"   -> LocalDate.now().minusDays(7);
            case "30d"  -> LocalDate.now().minusDays(30);
            case "90d"  -> LocalDate.now().minusDays(90);
            case "365d" -> LocalDate.now().minusDays(365);
            default     -> throw new IllegalArgumentException("Unknown period shorthand: " + period);
        };
    }

    /** Number of days between two dates (inclusive of start, exclusive of end). */
    public static long daysBetween(LocalDate start, LocalDate end) {
        return ChronoUnit.DAYS.between(start, end);
    }
}
