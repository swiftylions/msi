package ir.msi.education.application;

import ir.msi.education.domain.CourseDetails;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseTier;
import ir.msi.education.domain.CourseType;
import ir.msi.education.domain.PersianText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Validated course fields, shared by the owner's editor and the reviewer's corrections. */
public record CourseInput(@NotBlank @Size(max = 120) String title, @NotNull @Size(max = 5) List<@NotBlank String> topics,
        @NotNull CourseType type, @NotNull CourseLevel level, CourseTier tier,
        @NotNull @Size(max = 5000) String description) {

    private static String clean(String text) {
        return PersianText.normalize(text.strip());
    }

    public CourseDetails toDetails() {
        return new CourseDetails(clean(title), topics.stream().distinct().sorted().toList(), type, level, tier,
                clean(description));
    }
}
