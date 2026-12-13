package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import ir.msi.education.domain.PersianText;
import java.util.Collection;
import java.util.Locale;
import ir.msi.education.infrastructure.CourseRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The education module's public API. Owner methods never reveal other people's courses. */
@Service
@Transactional
public class CourseService {

    static final int PAGE_SIZE = 24;

    private final CourseRepository courses;
    private final Categories categories;

    CourseService(CourseRepository courses, Categories categories) {
        this.courses = courses;
        this.categories = categories;
    }

    public UUID create(UUID ownerId, CourseDetails details) {
        categories.require(details.topics());
        return courses.save(new Course(ownerId, details)).getId();
    }

    public void update(UUID ownerId, UUID courseId, CourseDetails details) {
        Course course = owned(ownerId, courseId);
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is locked");
        }
        categories.require(details.topics());
        course.apply(details);
    }

    /** Soft-deletes a course only when it belongs to the authenticated owner. */
    public void softDeleteOwned(UUID ownerId, UUID courseId) {
        owned(ownerId, courseId).softDelete();
    }

    /** Soft-deletes a course on behalf of an authorized staff member. */
    public void softDeleteByStaff(UUID courseId) {
        get(courseId).softDelete();
    }

    /** Entity restrictions make deleted courses invisible to normal repository reads. */
    public boolean isActive(UUID courseId) {
        return courses.findById(courseId).isPresent();
    }

    public List<Course> allActive() {
        return courses.findTop200ByOrderByCreatedAtDesc();
    }

    /** For the reviewer: changes a course that is locked for review. */
    public void correct(UUID courseId, CourseDetails details) {
        categories.require(details.topics());
        get(courseId).apply(details);
    }

    public Course owned(UUID ownerId, UUID courseId) {
        return courses.findByIdAndOwnerAccountId(courseId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Course> ownedBy(UUID ownerId) {
        return courses.findTop100ByOwnerAccountIdOrderByCreatedAtDesc(ownerId);
    }

    /** Searches within the given courses. A null type or level means any. */
    public Slice<Course> search(Collection<UUID> ids, String text, CourseType type, CourseLevel level, int page) {
        if (ids.isEmpty()) {
            return new SliceImpl<>(List.of());
        }
        String literal = PersianText.normalize(text.strip()).toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return courses.search(ids,
                type == null ? List.of(CourseType.values()) : List.of(type),
                level == null ? List.of(CourseLevel.values()) : List.of(level),
                "%" + literal + "%", PageRequest.of(page, PAGE_SIZE));
    }

    public Course get(UUID courseId) {
        return courses.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
