package com.undoschool.booking.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class AddSessionsRequest {

    @NotEmpty(message = "At least one session is required")
    @Valid
    private List<SessionInput> sessions;

    @Data
    public static class SessionInput {
        /**
         * ISO-8601 datetime string in the TEACHER's local timezone.
         * Example: "2025-06-07T18:00:00" (teacher is in America/New_York,
         * so this represents 6 PM ET — the service converts to UTC before storing).
         *
         * Alternatively, pass a full offset: "2025-06-07T18:00:00-04:00"
         * — we honor the explicit offset when present.
         */
        @NotNull(message = "startTime is required")
        private String startTime;

        @NotNull(message = "endTime is required")
        private String endTime;
    }
}
