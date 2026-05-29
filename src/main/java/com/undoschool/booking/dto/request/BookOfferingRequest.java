package com.undoschool.booking.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BookOfferingRequest {

    @NotNull(message = "offeringId is required")
    private Long offeringId;
}
