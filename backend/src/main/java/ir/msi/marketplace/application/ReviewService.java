package ir.msi.marketplace.application;

import ir.msi.education.application.CourseService;
import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.marketplace.domain.CourseListing;
import ir.msi.marketplace.domain.ListingStatus;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ReviewService {

    /** @param status DRAFT, or a {@link ListingStatus} name. */
    public record CourseState(UUID id, CourseDetails details, String status, String reviewNote) {
    }

    private final CourseService courses;
    private final CourseListingRepository listings;

    ReviewService(CourseService courses, CourseListingRepository listings) {
        this.courses = courses;
        this.listings = listings;
    }

    public List<CourseState> coursesOf(UUID ownerId) {
        return courses.ownedBy(ownerId).stream()
                .map(c -> state(c, listings.findById(c.getId()).orElse(null)))
                .toList();
    }

    public CourseState courseOf(UUID ownerId, UUID courseId) {
        Course course = courses.owned(ownerId, courseId);
        return state(course, listings.findById(courseId).orElse(null));
    }

    public void submit(UUID ownerId, UUID courseId) {
        Course course = courses.owned(ownerId, courseId);
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already submitted");
        }
        if (course.details().description().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "description required");
        }
        listings.findById(courseId).ifPresentOrElse(
                CourseListing::resubmit,
                () -> listings.save(CourseListing.submitted(courseId)));
        course.lock();
    }

    public List<CourseState> pending() {
        return listings.findTop100ByStatusOrderBySubmittedAt(ListingStatus.PENDING).stream()
                .map(l -> state(courses.get(l.getCourseId()), l))
                .toList();
    }

    public void approve(UUID reviewerId, UUID courseId) {
        pendingListing(courseId).approve(reviewerId);
    }

    public void reject(UUID reviewerId, UUID courseId, String note) {
        pendingListing(courseId).reject(reviewerId, note);
        courses.get(courseId).unlock();
    }

    private CourseListing pendingListing(UUID courseId) {
        CourseListing listing = listings.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (listing.getStatus() != ListingStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "not pending");
        }
        return listing;
    }

    private static CourseState state(Course course, CourseListing listing) {
        return new CourseState(course.getId(), course.details(),
                listing == null ? "DRAFT" : listing.getStatus().name(),
                listing == null ? null : listing.getReviewNote());
    }
}
