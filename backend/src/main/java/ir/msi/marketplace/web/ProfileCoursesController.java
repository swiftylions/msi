package ir.msi.marketplace.web;

import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.domain.Username;
import ir.msi.marketplace.application.CatalogService;
import ir.msi.marketplace.application.CatalogService.PublicCourse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The courses a person teaches and what that adds up to, for the public profile. */
@RestController
class ProfileCoursesController {

    /**
     * @param students people who bought and still have access, summed over the courses
     * @param ratingAverage average of all ratings of all courses; null while nobody has rated
     */
    record Stats(int courses, long students, long ratingCount, Double ratingAverage) {
    }

    record TeacherPage(Stats stats, List<PublicCourse> courses) {
    }

    private final ProfileService profiles;
    private final CatalogService catalog;

    ProfileCoursesController(ProfileService profiles, CatalogService catalog) {
        this.profiles = profiles;
        this.catalog = catalog;
    }

    @GetMapping("/api/profiles/{username}/courses")
    TeacherPage courses(@PathVariable String username) {
        UserProfile profile = Username.normalize(username).flatMap(profiles::byUsername)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<PublicCourse> mine = catalog.byOwner(profile.getAccountId());
        long votes = mine.stream().mapToLong(PublicCourse::ratingCount).sum();
        double stars = mine.stream().filter(c -> c.ratingAverage() != null)
                .mapToDouble(c -> c.ratingAverage() * c.ratingCount()).sum();
        return new TeacherPage(new Stats(mine.size(), mine.stream().mapToLong(PublicCourse::students).sum(), votes,
                votes == 0 ? null : stars / votes), mine);
    }
}
