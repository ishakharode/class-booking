package com.undoschool.booking.exception;

import com.undoschool.booking.dto.response.SessionResponse;
import lombok.Getter;

import java.util.List;

@Getter
public class BookingConflictException extends RuntimeException {

    private final List<SessionResponse> conflictingSessions;

    public BookingConflictException(String message, List<SessionResponse> conflictingSessions) {
        super(message);
        this.conflictingSessions = conflictingSessions;
    }
}
