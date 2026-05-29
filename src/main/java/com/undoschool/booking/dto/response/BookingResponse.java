package com.undoschool.booking.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class BookingResponse {
    private Long id;
    private Long parentId;
    private String parentName;
    private OfferingResponse offering;
    private String status;
    private String bookedAt;
}
