package com.undoschool.booking.config;

import com.undoschool.booking.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Centralises all timezone conversion logic.
 *
 * Design decisions:
 * - All times are stored as UTC Instant in the DB.
 * - Teachers submit times as local datetime strings (ISO-8601, no offset required).
 *   The offering's teacherTimezone is used to interpret them.
 * - Parents/students see times converted to their own IANA timezone.
 */
@Component
public class TimezoneUtil {

    /** ISO-8601 formatter without offset — for display strings. */
    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter ISO_OFFSET =
            DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private static final DateTimeFormatter ISO_LOCAL =
            DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /**
     * Parse a datetime string into a UTC Instant.
     *
     * Accepts:
     *   - Full ISO-8601 with offset: "2025-06-07T18:00:00-04:00"  → honour the offset
     *   - Local datetime without offset: "2025-06-07T18:00:00"     → interpret in contextTimezone
     */
    public Instant toUtc(String datetimeStr, String contextTimezone) {
        try {
            // Try with explicit offset first
            OffsetDateTime odt = OffsetDateTime.parse(datetimeStr, ISO_OFFSET);
            return odt.toInstant();
        } catch (DateTimeParseException ignored) {
            // Fall back to interpreting as local time in the given timezone
        }
        try {
            LocalDateTime ldt = LocalDateTime.parse(datetimeStr, ISO_LOCAL);
            ZoneId zoneId = parseZone(contextTimezone);
            return ldt.atZone(zoneId).toInstant();
        } catch (DateTimeParseException e) {
            throw new BadRequestException(
                    "Invalid datetime format: '" + datetimeStr +
                    "'. Use ISO-8601, e.g. '2025-06-07T18:00:00' or '2025-06-07T18:00:00-04:00'");
        }
    }

    /**
     * Format a UTC Instant into a human-readable local datetime string
     * for the given IANA timezone.
     */
    public String toLocalDisplay(Instant instant, String ianaTimezone) {
        ZoneId zone = parseZone(ianaTimezone);
        ZonedDateTime zdt = instant.atZone(zone);
        return zdt.format(DISPLAY_FORMATTER);
    }

    /** Return UTC ISO-8601 string for an Instant. */
    public String toUtcString(Instant instant) {
        return instant.toString(); // already UTC ISO-8601
    }

    private ZoneId parseZone(String ianaTimezone) {
        try {
            return ZoneId.of(ianaTimezone);
        } catch (DateTimeException e) {
            throw new BadRequestException("Unknown timezone: '" + ianaTimezone + "'");
        }
    }
}
