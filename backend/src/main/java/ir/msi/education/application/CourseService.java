package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.education.infrastructure.CourseRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The education module's public API. Owner methods never reveal other people's courses. */
@Service
@Transactional
public class CourseService {

    private final CourseRepository courses;

    CourseService(CourseRepository courses) {
        this.courses = courses;
    }

    public UUID create(UUID ownerId, CourseDetails details) {
        return courses.save(new Course(ownerId, details)).getId();
    }

    public void update(UUID ownerId, UUID courseId, CourseDetails details) {
        Course course = owned(ownerId, courseId);
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is locked");
        }
        course.apply(details);
    }

    /** For the reviewer: changes a course that is locked for review. */
    public void correct(UUID courseId, CourseDetails details) {
        get(courseId).apply(details);
    }

    public Course owned(UUID ownerId, UUID courseId) {
        return courses.findByIdAndOwnerAccountId(courseId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Course> ownedBy(UUID ownerId) {
        return courses.findTop100ByOwnerAccountIdOrderByCreatedAtDesc(ownerId);
    }

    public Course get(UUID courseId) {
        return courses.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
