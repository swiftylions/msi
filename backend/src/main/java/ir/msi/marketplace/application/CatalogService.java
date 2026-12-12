package ir.msi.marketplace.application;

import ir.msi.education.application.CourseService;
import ir.msi.education.domain.Course;
import ir.msi.education.domain.CourseDetails;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.marketplace.domain.ListingStatus;
import ir.msi.marketplace.infrastructure.CourseListingRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** What anyone may see: published courses only, and nothing internal about them. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    public record Instructor(String username, String displayName) {
    }

    public record PublicCourse(UUID id, CourseDetails details, Instructor instructor) {
    }

    public record Results(List<PublicCourse> items, boolean hasMore) {
    }

    private final CourseService courses;
    private final ProfileService profiles;
    private final CourseListingRepository listings;

    CatalogService(CourseService courses, ProfileService profiles, CourseListingRepository listings) {
        this.courses = courses;
        this.profiles = profiles;
        this.listings = listings;
    }

    public Results search(String text, CourseType type, CourseLevel level, int page) {
        var slice = courses.search(listings.courseIdsByStatus(ListingStatus.PUBLISHED), text, type, level, page);
        return new Results(present(slice.getContent()), slice.hasNext());
    }

    public PublicCourse course(UUID id) {
        if (!listings.existsByCourseIdAndStatus(id, ListingStatus.PUBLISHED)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return present(List.of(courses.get(id))).getFirst();
    }

    private List<PublicCourse> present(List<Course> found) {
        Map<UUID, UserProfile> owners = profiles
                .byAccountIds(found.stream().map(Course::getOwnerAccountId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(UserProfile::getAccountId, Function.identity()));
        return found.stream().map(course -> {
            UserProfile owner = owners.get(course.getOwnerAccountId());
            return new PublicCourse(course.getId(), course.details(),
                    owner == null ? null : new Instructor(owner.getUsername(), owner.getDisplayName()));
        }).toList();
    }
}
