package com.undoschool.booking.service;

import com.undoschool.booking.config.TimezoneUtil;
import com.undoschool.booking.dto.request.AddSessionsRequest;
import com.undoschool.booking.dto.request.CreateOfferingRequest;
import com.undoschool.booking.dto.response.OfferingResponse;
import com.undoschool.booking.dto.response.SessionResponse;
import com.undoschool.booking.exception.BadRequestException;
import com.undoschool.booking.exception.ResourceNotFoundException;
import com.undoschool.booking.model.*;
import com.undoschool.booking.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OfferingService {

    private final OfferingRepository offeringRepository;
    private final CourseRepository   courseRepository;
    private final UserRepository     userRepository;
    private final SessionRepository  sessionRepository;
    private final TimezoneUtil       timezoneUtil;

    // ---------------------------------------------------------------
    // Teacher: create offering
    // ---------------------------------------------------------------

    @Transactional
    public OfferingResponse createOffering(Long teacherId, CreateOfferingRequest req) {
        User teacher = getUserByIdAndRole(teacherId, User.Role.TEACHER);
        Course course = courseRepository.findById(req.getCourseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course", req.getCourseId()));

        if (!course.getTeacher().getId().equals(teacherId)) {
            throw new BadRequestException("Teacher does not own this course");
        }

        Offering offering = Offering.builder()
                .course(course)
                .teacher(teacher)
                .title(req.getTitle())
                .description(req.getDescription())
                .teacherTimezone(teacher.getTimezone())
                .maxStudents(req.getMaxStudents())
                .status(Offering.Status.PUBLISHED)   // publish immediately for simplicity
                .build();

        Offering saved = offeringRepository.save(offering);
        log.info("Offering {} created by teacher {}", saved.getId(), teacherId);
        return toOfferingResponse(saved, teacher.getTimezone());
    }

    // ---------------------------------------------------------------
    // Teacher: add sessions
    // ---------------------------------------------------------------

    @Transactional
    public OfferingResponse addSessions(Long teacherId, Long offeringId,
                                        AddSessionsRequest req) {
        User teacher = getUserByIdAndRole(teacherId, User.Role.TEACHER);
        Offering offering = getOfferingOwnedByTeacher(offeringId, teacherId);

        List<Session> sessions = new ArrayList<>();
        for (AddSessionsRequest.SessionInput input : req.getSessions()) {
            Instant start = timezoneUtil.toUtc(input.getStartTime(), teacher.getTimezone());
            Instant end   = timezoneUtil.toUtc(input.getEndTime(),   teacher.getTimezone());

            if (!end.isAfter(start)) {
                throw new BadRequestException(
                        "Session endTime must be after startTime for: " + input.getStartTime());
            }

            sessions.add(Session.builder()
                    .offering(offering)
                    .teacher(teacher)
                    .startTime(start)
                    .endTime(end)
                    .build());
        }

        sessionRepository.saveAll(sessions);
        log.info("Added {} sessions to offering {}", sessions.size(), offeringId);

        // Reload offering with sessions
        Offering refreshed = offeringRepository.findById(offeringId).orElseThrow();
        return toOfferingResponse(refreshed, teacher.getTimezone());
    }

    // ---------------------------------------------------------------
    // Teacher: view own offerings
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<OfferingResponse> getTeacherOfferings(Long teacherId) {
        User teacher = getUserByIdAndRole(teacherId, User.Role.TEACHER);
        List<Offering> offerings =
                offeringRepository.findByTeacherIdOrderByCreatedAtDesc(teacherId);

        return offerings.stream()
                .map(o -> toOfferingResponse(o, teacher.getTimezone()))
                .toList();
    }

    // ---------------------------------------------------------------
    // Shared: view all published offerings (parents see this too)
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<OfferingResponse> getAvailableOfferings(String viewerTimezone) {
        List<Offering> offerings = offeringRepository.findAllPublished();
        String tz = (viewerTimezone != null && !viewerTimezone.isBlank())
                ? viewerTimezone : "UTC";

        return offerings.stream()
                .map(o -> toOfferingResponse(o, tz))
                .toList();
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    private User getUserByIdAndRole(Long userId, User.Role role) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        if (user.getRole() != role) {
            throw new BadRequestException("User " + userId + " is not a " + role.name().toLowerCase());
        }
        return user;
    }

    private Offering getOfferingOwnedByTeacher(Long offeringId, Long teacherId) {
        Offering offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> new ResourceNotFoundException("Offering", offeringId));
        if (!offering.getTeacher().getId().equals(teacherId)) {
            throw new BadRequestException("Teacher does not own offering " + offeringId);
        }
        return offering;
    }

    public OfferingResponse toOfferingResponse(Offering offering, String viewerTimezone) {
        List<Session> sessions = sessionRepository
                .findByOfferingIdOrderByStartTimeAsc(offering.getId());

        List<SessionResponse> sessionResponses = sessions.stream()
                .map(s -> toSessionResponse(s, viewerTimezone))
                .toList();

        return OfferingResponse.builder()
                .id(offering.getId())
                .courseId(offering.getCourse().getId())
                .courseTitle(offering.getCourse().getTitle())
                .teacherId(offering.getTeacher().getId())
                .teacherName(offering.getTeacher().getName())
                .title(offering.getTitle())
                .description(offering.getDescription())
                .teacherTimezone(offering.getTeacherTimezone())
                .maxStudents(offering.getMaxStudents())
                .status(offering.getStatus().name())
                .sessions(sessionResponses)
                .createdAt(timezoneUtil.toUtcString(offering.getCreatedAt()))
                .build();
    }

    public SessionResponse toSessionResponse(Session session, String viewerTimezone) {
        return SessionResponse.builder()
                .id(session.getId())
                .offeringId(session.getOffering().getId())
                .teacherId(session.getTeacher().getId())
                .startTimeUtc(timezoneUtil.toUtcString(session.getStartTime()))
                .endTimeUtc(timezoneUtil.toUtcString(session.getEndTime()))
                .startTimeLocal(timezoneUtil.toLocalDisplay(session.getStartTime(), viewerTimezone))
                .endTimeLocal(timezoneUtil.toLocalDisplay(session.getEndTime(), viewerTimezone))
                .displayTimezone(viewerTimezone)
                .build();
    }
}
