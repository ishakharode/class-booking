package com.undoschool.booking.controller;

import com.undoschool.booking.dto.request.BookOfferingRequest;
import com.undoschool.booking.dto.response.ApiResponse;
import com.undoschool.booking.dto.response.BookingResponse;
import com.undoschool.booking.dto.response.OfferingResponse;
import com.undoschool.booking.model.User;
import com.undoschool.booking.repository.UserRepository;
import com.undoschool.booking.service.BookingService;
import com.undoschool.booking.service.OfferingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * Parent/student-facing APIs.
 *
 * Session times are automatically converted to the parent's timezone
 * (stored in their user profile) so parents always see times in their
 * local time.
 */
@RestController
@RequestMapping("/api/v1/parent")
@RequiredArgsConstructor
@Tag(name = "Parent APIs", description = "APIs for parents/students to browse and book offerings")
public class ParentController {

    private final BookingService  bookingService;
    private final OfferingService offeringService;
    private final UserRepository  userRepository;

    // ── Offerings ──────────────────────────────────────────────────

    @Operation(
        summary = "Browse all available offerings",
        description = """
            Returns all published offerings.
            Session times are shown in the parent's local timezone (from their profile).
            Pass an optional `timezone` query param to override (e.g. "Asia/Kolkata").
            """
    )
    @GetMapping("/offerings")
    public ResponseEntity<ApiResponse<List<OfferingResponse>>> getAvailableOfferings(
            @Parameter(description = "Parent's user ID")
            @RequestHeader(value = "X-User-Id", required = false) Long parentId,
            @Parameter(description = "IANA timezone override, e.g. Asia/Kolkata")
            @RequestParam(required = false) String timezone) {

        String viewerTz = resolveTimezone(parentId, timezone);
        List<OfferingResponse> offerings = offeringService.getAvailableOfferings(viewerTz);
        return ResponseEntity.ok(ApiResponse.ok(offerings));
    }

    // ── Bookings ───────────────────────────────────────────────────

    @Operation(
        summary = "Book an offering",
        description = """
            Books the entire offering (all sessions together).
            Returns HTTP 409 Conflict if any session in the offering overlaps
            with a session in an already-booked offering.
            """
    )
    @PostMapping("/bookings")
    public ResponseEntity<ApiResponse<BookingResponse>> bookOffering(
            @RequestHeader("X-User-Id") Long parentId,
            @Valid @RequestBody BookOfferingRequest req) {

        BookingResponse response = bookingService.bookOffering(parentId, req.getOfferingId());
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Offering booked successfully", response));
    }

    @Operation(summary = "Get all bookings for this parent")
    @GetMapping("/bookings")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getMyBookings(
            @RequestHeader("X-User-Id") Long parentId) {

        List<BookingResponse> bookings = bookingService.getParentBookings(parentId);
        return ResponseEntity.ok(ApiResponse.ok(bookings));
    }

    @Operation(summary = "Cancel a booking")
    @DeleteMapping("/bookings/{bookingId}")
    public ResponseEntity<ApiResponse<BookingResponse>> cancelBooking(
            @RequestHeader("X-User-Id") Long parentId,
            @PathVariable Long bookingId) {

        BookingResponse response = bookingService.cancelBooking(parentId, bookingId);
        return ResponseEntity.ok(ApiResponse.ok("Booking cancelled", response));
    }

    // ── Helpers ────────────────────────────────────────────────────

    private String resolveTimezone(Long parentId, String timezoneOverride) {
        if (timezoneOverride != null && !timezoneOverride.isBlank()) {
            return timezoneOverride;
        }
        if (parentId != null) {
            Optional<User> user = userRepository.findById(parentId);
            if (user.isPresent()) {
                return user.get().getTimezone();
            }
        }
        return "UTC";
    }
}
