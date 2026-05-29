package com.undoschool.booking.controller;

import com.undoschool.booking.dto.request.AddSessionsRequest;
import com.undoschool.booking.dto.request.CreateOfferingRequest;
import com.undoschool.booking.dto.response.ApiResponse;
import com.undoschool.booking.dto.response.OfferingResponse;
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

/**
 * Teacher-facing APIs.
 *
 * Authentication is simplified: pass the teacher's user ID as the
 * X-User-Id header. In production this would be a JWT / session token.
 */
@RestController
@RequestMapping("/api/v1/teacher")
@RequiredArgsConstructor
@Tag(name = "Teacher APIs", description = "APIs for teachers to manage offerings and sessions")
public class TeacherController {

    private final OfferingService offeringService;

    // ── Offerings ──────────────────────────────────────────────────

    @Operation(summary = "Create a new offering for a course")
    @PostMapping("/offerings")
    public ResponseEntity<ApiResponse<OfferingResponse>> createOffering(
            @Parameter(description = "Teacher's user ID", required = true)
            @RequestHeader("X-User-Id") Long teacherId,
            @Valid @RequestBody CreateOfferingRequest req) {

        OfferingResponse response = offeringService.createOffering(teacherId, req);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Offering created successfully", response));
    }

    @Operation(summary = "Get all offerings created by this teacher")
    @GetMapping("/offerings")
    public ResponseEntity<ApiResponse<List<OfferingResponse>>> getMyOfferings(
            @RequestHeader("X-User-Id") Long teacherId) {

        List<OfferingResponse> offerings = offeringService.getTeacherOfferings(teacherId);
        return ResponseEntity.ok(ApiResponse.ok(offerings));
    }

    // ── Sessions ───────────────────────────────────────────────────

    @Operation(
        summary = "Add sessions to an offering",
        description = """
            Times should be in the teacher's local timezone (ISO-8601 without offset),
            or include an explicit UTC offset.
            
            Examples:
            - "2025-06-07T18:00:00"        → interpreted as teacher's local time
            - "2025-06-07T18:00:00-04:00"  → explicit offset honoured
            """
    )
    @PostMapping("/offerings/{offeringId}/sessions")
    public ResponseEntity<ApiResponse<OfferingResponse>> addSessions(
            @RequestHeader("X-User-Id") Long teacherId,
            @PathVariable Long offeringId,
            @Valid @RequestBody AddSessionsRequest req) {

        OfferingResponse response = offeringService.addSessions(teacherId, offeringId, req);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Sessions added successfully", response));
    }
}
