package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseTier;
import ir.msi.education.domain.CourseType;
import ir.msi.education.domain.PersianText;
import java.util.Collection;
import java.util.Locale;
import ir.msi.education.infrastructure.CourseRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The education module's public API. Owner methods never reveal other people's courses. */
@Service
@Transactional
public class CourseService {

    public static final int PAGE_SIZE = 24;

    private final CourseRepository courses;
    private final Categories categories;

    private final JdbcClient jdbc;

    CourseService(CourseRepository courses, Categories categories, JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.courses = courses;
        this.categories = categories;
    }

    public UUID create(UUID ownerId, CourseDetails details) {
        categories.require(details.topics());
        return courses.save(new Course(ownerId, nextNumber(ownerId), details)).getId();
    }

    /** Counts up for ever: a deleted course keeps its number, so an address is never handed to a different course. */
    private int nextNumber(UUID ownerId) {
        return jdbc.sql("INSERT INTO education.course_counter AS c (owner_account_id, last_number) VALUES (:o, 1) "
                + "ON CONFLICT (owner_account_id) DO UPDATE SET last_number = c.last_number + 1 RETURNING last_number")
                .param("o", ownerId).query(Integer.class).single();
    }

    public Optional<Course> findByNumber(UUID ownerId, int number) {
        return courses.findByOwnerAccountIdAndNumberAndDeletedAtIsNull(ownerId, number);
    }

    public void update(Editor editor, UUID courseId, CourseDetails details) {
        Course course = editor.staff() ? get(courseId) : owned(editor.accountId(), courseId);
        if (!editor.staff() && !course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is locked");
        }
        categories.require(details.topics());
        course.apply(details);
    }

    /** Courses staff can act on: not in a trash and not already suspended. */
    public List<Course> manageable() {
        return courses.findTop200ByDeletedAtIsNullAndSuspendedAtIsNullOrderByCreatedAtDesc();
    }

    /** Empty for a course in the trash. */
    public Optional<Course> find(UUID courseId) {
        return courses.findByIdAndDeletedAtIsNull(courseId);
    }

    /** For the reviewer: changes a course that is locked for review. */
    public void correct(UUID courseId, CourseDetails details) {
        categories.require(details.topics());
        get(courseId).apply(details);
    }

    public Course owned(UUID ownerId, UUID courseId) {
        return courses.findByIdAndOwnerAccountIdAndDeletedAtIsNull(courseId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Course> ownedBy(UUID ownerId) {
        return courses.findTop100ByOwnerAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(ownerId);
    }

    /**
     * Searches the visible courses among the given ones. A null type or level means any.
     *
     * @param hiddenOwners accounts whose courses must not show
     */
    public Slice<Course> search(Collection<UUID> ids, Collection<UUID> hiddenOwners, CourseSearch wanted, int page) {
        return run(ids, hiddenOwners, wanted, PageRequest.of(page, PAGE_SIZE, wanted.order().sort));
    }

    /** Every match, newest first: for orders the database cannot do, which the caller sorts and pages. */
    public List<Course> searchAll(Collection<UUID> ids, Collection<UUID> hiddenOwners, CourseSearch wanted) {
        return run(ids, hiddenOwners, wanted, Pageable.unpaged(wanted.order().sort)).getContent();
    }

    private Slice<Course> run(Collection<UUID> ids, Collection<UUID> hiddenOwners, CourseSearch wanted,
            Pageable page) {
        if (ids.isEmpty()) {
            return new SliceImpl<>(List.of());
        }
        String literal = PersianText.normalize(wanted.text().strip()).toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        CourseType type = wanted.type();
        CourseLevel level = wanted.level();
        CourseSearch.Length length = wanted.length();
        // "in" and "not in" need at least one value.
        return courses.search(ids, hiddenOwners.isEmpty() ? List.of(new UUID(0, 0)) : hiddenOwners,
                type == null ? List.of(CourseType.values()) : List.of(type),
                level == null ? List.of(CourseLevel.values()) : List.of(level),
                wanted.tiers().isEmpty(), wanted.tiers().isEmpty() ? List.of(CourseTier.values()) : wanted.tiers(),
                wanted.topics().isEmpty(), wanted.topics().isEmpty() ? List.of("") : wanted.topics(),
                length == null ? 0 : length.minSeconds, length == null ? Long.MAX_VALUE : length.maxSeconds,
                "%" + literal + "%", page);
    }

    public Course get(UUID courseId) {
        return courses.findByIdAndDeletedAtIsNull(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
