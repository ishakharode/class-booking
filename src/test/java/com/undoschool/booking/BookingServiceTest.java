package com.undoschool.booking;

import com.undoschool.booking.config.TimezoneUtil;
import com.undoschool.booking.dto.request.AddSessionsRequest;
import com.undoschool.booking.dto.request.CreateOfferingRequest;
import com.undoschool.booking.dto.response.BookingResponse;
import com.undoschool.booking.dto.response.OfferingResponse;
import com.undoschool.booking.exception.BadRequestException;
import com.undoschool.booking.exception.BookingConflictException;
import com.undoschool.booking.model.*;
import com.undoschool.booking.repository.*;
import com.undoschool.booking.service.BookingService;
import com.undoschool.booking.service.OfferingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BookingServiceTest {

    @Autowired UserRepository     userRepository;
    @Autowired CourseRepository   courseRepository;
    @Autowired OfferingService    offeringService;
    @Autowired BookingService     bookingService;

    User teacher;
    User parent1;
    User parent2;
    Course course;

    @BeforeEach
    void setUp() {
        teacher = userRepository.save(User.builder()
                .name("Teacher Alice").email("talice@test.com")
                .role(User.Role.TEACHER).timezone("America/New_York").build());

        parent1 = userRepository.save(User.builder()
                .name("Parent Bob").email("pbob@test.com")
                .role(User.Role.PARENT).timezone("Europe/London").build());

        parent2 = userRepository.save(User.builder()
                .name("Parent Carol").email("pcarol@test.com")
                .role(User.Role.PARENT).timezone("Asia/Tokyo").build());

        course = courseRepository.save(Course.builder()
                .title("Minecraft Coding").description("Fun coding")
                .teacher(teacher).build());
    }

    private OfferingResponse createOfferingWithSessions(String title,
                                                         String start1, String end1,
                                                         String start2, String end2) {
        CreateOfferingRequest createReq = new CreateOfferingRequest();
        createReq.setCourseId(course.getId());
        createReq.setTitle(title);
        createReq.setMaxStudents(20);
        OfferingResponse offering = offeringService.createOffering(teacher.getId(), createReq);

        AddSessionsRequest sessionsReq = new AddSessionsRequest();
        AddSessionsRequest.SessionInput s1 = new AddSessionsRequest.SessionInput();
        s1.setStartTime(start1); s1.setEndTime(end1);
        AddSessionsRequest.SessionInput s2 = new AddSessionsRequest.SessionInput();
        s2.setStartTime(start2); s2.setEndTime(end2);
        sessionsReq.setSessions(List.of(s1, s2));
        return offeringService.addSessions(teacher.getId(), offering.getId(), sessionsReq);
    }

    // ── Timezone conversion ────────────────────────────────────────

    @Test
    @DisplayName("Session times are displayed in viewer's local timezone")
    void sessionTimesConvertedToViewerTimezone() {
        // Teacher in America/New_York submits 6 PM ET
        OfferingResponse offering = createOfferingWithSessions(
                "Timezone Test",
                "2025-06-07T18:00:00", "2025-06-07T19:00:00",
                "2025-06-14T18:00:00", "2025-06-14T19:00:00");

        // UTC equivalent of 6 PM ET (EDT = UTC-4) is 22:00
        assertThat(offering.getSessions().get(0).getStartTimeUtc())
                .contains("22:00:00");

        // Viewed by parent in Europe/London (BST = UTC+1) → 23:00
        List<OfferingResponse> parentView = offeringService
                .getAvailableOfferings("Europe/London");
        OfferingResponse parentOffering = parentView.stream()
                .filter(o -> o.getId().equals(offering.getId()))
                .findFirst().orElseThrow();

        assertThat(parentOffering.getSessions().get(0).getStartTimeLocal())
                .contains("23:00:00");
        assertThat(parentOffering.getSessions().get(0).getDisplayTimezone())
                .isEqualTo("Europe/London");
    }

    // ── Booking happy path ─────────────────────────────────────────

    @Test
    @DisplayName("Parent can successfully book a published offering")
    void successfulBooking() {
        OfferingResponse offering = createOfferingWithSessions(
                "Saturday Batch",
                "2025-06-07T17:00:00", "2025-06-07T18:00:00",
                "2025-06-14T17:00:00", "2025-06-14T18:00:00");

        BookingResponse booking = bookingService.bookOffering(
                parent1.getId(), offering.getId());

        assertThat(booking.getId()).isNotNull();
        assertThat(booking.getStatus()).isEqualTo("CONFIRMED");
        assertThat(booking.getOffering().getId()).isEqualTo(offering.getId());
    }

    // ── Duplicate booking prevention ──────────────────────────────

    @Test
    @DisplayName("Parent cannot book the same offering twice")
    void duplicateBookingRejected() {
        OfferingResponse offering = createOfferingWithSessions(
                "Evening Batch",
                "2025-06-07T19:00:00", "2025-06-07T20:00:00",
                "2025-06-14T19:00:00", "2025-06-14T20:00:00");

        bookingService.bookOffering(parent1.getId(), offering.getId());

        assertThatThrownBy(() ->
                bookingService.bookOffering(parent1.getId(), offering.getId()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already booked");
    }

    // ── Conflict detection ─────────────────────────────────────────

    @Test
    @DisplayName("Parent cannot book two offerings whose sessions overlap")
    void conflictingBookingRejected() {
        // Offering A: June 14, 5 PM–6 PM ET
        OfferingResponse offeringA = createOfferingWithSessions(
                "Minecraft Coding - Saturday",
                "2025-06-07T17:00:00", "2025-06-07T18:00:00",
                "2025-06-14T17:00:00", "2025-06-14T18:00:00");

        // Offering B: June 14, 5:30 PM–6:30 PM ET (overlaps with A)
        OfferingResponse offeringB = createOfferingWithSessions(
                "Roblox Game Design",
                "2025-06-07T17:30:00", "2025-06-07T18:30:00",
                "2025-06-14T17:30:00", "2025-06-14T18:30:00");

        // Book A first
        bookingService.bookOffering(parent1.getId(), offeringA.getId());

        // Attempt B → should be rejected
        assertThatThrownBy(() ->
                bookingService.bookOffering(parent1.getId(), offeringB.getId()))
                .isInstanceOf(BookingConflictException.class)
                .hasMessageContaining("conflict");
    }

    @Test
    @DisplayName("Non-overlapping offerings can both be booked")
    void nonOverlappingBookingsAllowed() {
        // Offering A: Saturday 5 PM–6 PM
        OfferingResponse offeringA = createOfferingWithSessions(
                "Saturday Morning Class",
                "2025-06-07T09:00:00", "2025-06-07T10:00:00",
                "2025-06-14T09:00:00", "2025-06-14T10:00:00");

        // Offering B: Saturday 7 PM–8 PM (no overlap)
        OfferingResponse offeringB = createOfferingWithSessions(
                "Saturday Evening Class",
                "2025-06-07T19:00:00", "2025-06-07T20:00:00",
                "2025-06-14T19:00:00", "2025-06-14T20:00:00");

        bookingService.bookOffering(parent1.getId(), offeringA.getId());

        // Should succeed — no overlap
        BookingResponse secondBooking = bookingService.bookOffering(
                parent1.getId(), offeringB.getId());
        assertThat(secondBooking.getStatus()).isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("Different parents can book the same offering")
    void multipleParentsCanBookSameOffering() {
        OfferingResponse offering = createOfferingWithSessions(
                "Shared Offering",
                "2025-07-05T10:00:00", "2025-07-05T11:00:00",
                "2025-07-12T10:00:00", "2025-07-12T11:00:00");

        BookingResponse b1 = bookingService.bookOffering(parent1.getId(), offering.getId());
        BookingResponse b2 = bookingService.bookOffering(parent2.getId(), offering.getId());

        assertThat(b1.getStatus()).isEqualTo("CONFIRMED");
        assertThat(b2.getStatus()).isEqualTo("CONFIRMED");
        assertThat(b1.getId()).isNotEqualTo(b2.getId());
    }

    // ── Get bookings ───────────────────────────────────────────────

    @Test
    @DisplayName("Parent can view all their confirmed bookings with session details")
    void getParentBookings() {
        OfferingResponse offering = createOfferingWithSessions(
                "Art Class",
                "2025-08-02T14:00:00", "2025-08-02T15:00:00",
                "2025-08-09T14:00:00", "2025-08-09T15:00:00");

        bookingService.bookOffering(parent1.getId(), offering.getId());

        List<BookingResponse> bookings = bookingService.getParentBookings(parent1.getId());
        assertThat(bookings).hasSize(1);
        assertThat(bookings.get(0).getOffering().getSessions()).hasSize(2);
        // Times shown in parent's timezone (Europe/London)
        assertThat(bookings.get(0).getOffering().getSessions().get(0).getDisplayTimezone())
                .isEqualTo("Europe/London");
    }

    // ── Cancel booking ─────────────────────────────────────────────

    @Test
    @DisplayName("Parent can cancel a booking, then re-book the same offering")
    void cancelAndRebook() {
        OfferingResponse offering = createOfferingWithSessions(
                "Python Bootcamp",
                "2025-09-06T10:00:00", "2025-09-06T11:00:00",
                "2025-09-13T10:00:00", "2025-09-13T11:00:00");

        BookingResponse booking = bookingService.bookOffering(parent1.getId(), offering.getId());
        bookingService.cancelBooking(parent1.getId(), booking.getId());

        // After cancellation, no active conflict — can book again
        BookingResponse newBooking = bookingService.bookOffering(
                parent1.getId(), offering.getId());
        assertThat(newBooking.getStatus()).isEqualTo("CONFIRMED");
    }
}
