package com.undoschool.booking.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SessionResponse {
    private Long id;
    private Long offeringId;
    private Long teacherId;

    /** UTC ISO-8601 — always present */
    private String startTimeUtc;
    private String endTimeUtc;

    /**
     * Localized to the requesting user's timezone.
     * Null when timezone info is not available.
     */
    private String startTimeLocal;
    private String endTimeLocal;
    private String displayTimezone;
}
