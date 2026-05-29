package com.undoschool.booking;

import com.undoschool.booking.config.TimezoneUtil;
import com.undoschool.booking.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

class TimezoneUtilTest {

    private final TimezoneUtil util = new TimezoneUtil();

    @Test
    void convertsLocalTimeToUtc_NewYork() {
        // America/New_York in June = EDT (UTC-4)
        Instant result = util.toUtc("2025-06-07T18:00:00", "America/New_York");
        assertThat(result.toString()).isEqualTo("2025-06-07T22:00:00Z");
    }

    @Test
    void convertsLocalTimeToUtc_Kolkata() {
        // Asia/Kolkata = UTC+5:30
        Instant result = util.toUtc("2025-06-07T18:00:00", "Asia/Kolkata");
        assertThat(result.toString()).isEqualTo("2025-06-07T12:30:00Z");
    }

    @Test
    void honoursExplicitOffsetInDatetime() {
        // Explicit offset should override the context timezone
        Instant result = util.toUtc("2025-06-07T18:00:00-04:00", "Asia/Kolkata");
        assertThat(result.toString()).isEqualTo("2025-06-07T22:00:00Z");
    }

    @Test
    void formatsInstantInLocalTimezone() {
        Instant instant = Instant.parse("2025-06-07T22:00:00Z");
        String display = util.toLocalDisplay(instant, "America/New_York");
        assertThat(display).isEqualTo("2025-06-07 18:00:00");
    }

    @Test
    void throwsBadRequestForInvalidTimezone() {
        assertThatThrownBy(() -> util.toUtc("2025-06-07T18:00:00", "Invalid/Zone"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unknown timezone");
    }

    @Test
    void throwsBadRequestForInvalidDatetime() {
        assertThatThrownBy(() -> util.toUtc("not-a-date", "UTC"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid datetime format");
    }
}
