package com.undoschool.booking.service;

import com.undoschool.booking.dto.response.BookingResponse;
import com.undoschool.booking.dto.response.SessionResponse;
import com.undoschool.booking.exception.BadRequestException;
import com.undoschool.booking.exception.BookingConflictException;
import com.undoschool.booking.exception.ResourceNotFoundException;
import com.undoschool.booking.model.*;
import com.undoschool.booking.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * BookingService handles all parent booking operations.
 *
 * ── Concurrency Strategy ──────────────────────────────────────────
 *
 * Problem: Two parents (or the same parent via duplicate requests)
 * can simultaneously attempt to book the same offering, leading to
 * race conditions that bypass application-level conflict checks.
 *
 * Solution (layered defence):
 *
 * 1. SERIALIZABLE isolation (Isolation.SERIALIZABLE) on bookOffering()
 *    ensures the DB serializes concurrent transactions that read and
 *    write the same rows — no phantom reads or write skew.
 *
 * 2. Pessimistic write lock (SELECT … FOR UPDATE) on the Offering row
 *    before conflict checking. This ensures that two concurrent
 *    booking requests for the same offering are serialized:
 *    only one can hold the lock at a time.
 *
 * 3. Unique DB constraint (uq_booking on parent_id + offering_id)
 *    acts as a final safety net for duplicate requests by the same
 *    parent — DataIntegrityViolationException is caught and converted
 *    to a meaningful error.
 *
 * Result:
 * - Multiple parents booking the same offering → all succeed (unless
 *   capacity is exceeded in a future extension).
 * - A parent sending duplicate booking requests → only one succeeds.
 * - Overlapping offerings → conflict detection prevents second booking.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingService {

    private final BookingRepository  bookingRepository;
    private final OfferingRepository offeringRepository;
    private final UserRepository     userRepository;
    private final SessionRepository  sessionRepository;
    private final OfferingService    offeringService;
    private final EntityManager      entityManager;

    // ---------------------------------------------------------------
    // Book an offering
    // ---------------------------------------------------------------

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public BookingResponse bookOffering(Long parentId, Long offeringId) {

        User parent = getParent(parentId);

        // ── 1. Pessimistic write lock on the offering row ──────────
        //    Serializes concurrent booking attempts for the same offering.
        Offering offering = entityManager.find(
                Offering.class, offeringId, LockModeType.PESSIMISTIC_WRITE);
        if (offering == null) {
            throw new ResourceNotFoundException("Offering", offeringId);
        }

        if (offering.getStatus() != Offering.Status.PUBLISHED) {
            throw new BadRequestException("Offering is not available for booking");
        }

        // ── 2. Check for duplicate booking by this parent ──────────
        if (bookingRepository.existsByParentIdAndOfferingIdAndStatus(
                parentId, offeringId, Booking.Status.CONFIRMED)) {
            throw new BadRequestException("You have already booked this offering");
        }

        // ── 3. Conflict detection ───────────────────────────────────
        //    Find sessions in the target offering that clash with any
        //    session the parent has already booked.
        List<Session> conflicts = sessionRepository
                .findConflictingSessionsForParent(parentId, offeringId);

        if (!conflicts.isEmpty()) {
            List<SessionResponse> conflictDtos = conflicts.stream()
                    .map(s -> offeringService.toSessionResponse(s, parent.getTimezone()))
                    .toList();
            throw new BookingConflictException(
                    "Booking conflicts with " + conflicts.size() +
                    " already booked session(s). See conflictingSessions for details.",
                    conflictDtos);
        }

        // ── 4. Create booking ───────────────────────────────────────
        Booking booking = Booking.builder()
                .parent(parent)
                .offering(offering)
                .status(Booking.Status.CONFIRMED)
                .build();

        try {
            Booking saved = bookingRepository.save(booking);
            bookingRepository.flush();  // flush to surface DB constraint violations now
            log.info("Booking {} created: parent={} offering={}", saved.getId(), parentId, offeringId);
            return toBookingResponse(saved, parent.getTimezone());

        } catch (DataIntegrityViolationException e) {
            // Unique constraint violation — duplicate concurrent request
            throw new BadRequestException("Booking already exists for this offering (concurrent request)");
        }
    }

    // ---------------------------------------------------------------
    // View parent's bookings
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<BookingResponse> getParentBookings(Long parentId) {
        User parent = getParent(parentId);
        List<Booking> bookings = bookingRepository.findByParentId(parentId);
        return bookings.stream()
                .map(b -> toBookingResponse(b, parent.getTimezone()))
                .toList();
    }

    // ---------------------------------------------------------------
    // Cancel a booking
    // ---------------------------------------------------------------

    @Transactional
    public BookingResponse cancelBooking(Long parentId, Long bookingId) {
        User parent = getParent(parentId);
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));

        if (!booking.getParent().getId().equals(parentId)) {
            throw new BadRequestException("Booking does not belong to this parent");
        }
        if (booking.getStatus() == Booking.Status.CANCELLED) {
            throw new BadRequestException("Booking is already cancelled");
        }

        booking.setStatus(Booking.Status.CANCELLED);
        return toBookingResponse(bookingRepository.save(booking), parent.getTimezone());
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private User getParent(Long parentId) {
        User user = userRepository.findById(parentId)
                .orElseThrow(() -> new ResourceNotFoundException("User", parentId));
        if (user.getRole() != User.Role.PARENT) {
            throw new BadRequestException("User " + parentId + " is not a parent");
        }
        return user;
    }

    private BookingResponse toBookingResponse(Booking booking, String viewerTimezone) {
        return BookingResponse.builder()
                .id(booking.getId())
                .parentId(booking.getParent().getId())
                .parentName(booking.getParent().getName())
                .offering(offeringService.toOfferingResponse(
                        booking.getOffering(), viewerTimezone))
                .status(booking.getStatus().name())
                .bookedAt(booking.getBookedAt() != null
                        ? booking.getBookedAt().toString() : null)
                .build();
    }
}
