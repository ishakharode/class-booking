package com.undoschool.booking.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateOfferingRequest {

    @NotNull(message = "courseId is required")
    private Long courseId;

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    /**
     * Max number of students allowed in this offering.
     */
    @Min(value = 1, message = "maxStudents must be at least 1")
    private int maxStudents = 30;
}
