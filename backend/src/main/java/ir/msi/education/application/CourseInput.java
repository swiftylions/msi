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
import java.util.Objects;

/** Validated course fields, shared by the owner's editor and the reviewer's corrections. */
public record CourseInput(@NotBlank @Size(max = 120) String title, @NotNull @Size(max = 5) List<@NotBlank String> topics,
        @NotNull CourseType type, @NotNull CourseLevel level, CourseTier tier,
        @NotNull @Size(max = 5000) String description,
        @Size(max = 10) List<@Size(max = 200) String> outcomes,
        @Size(max = 10) List<@Size(max = 200) String> requirements,
        @Size(max = 10) List<@Size(max = 200) String> audience) {

    /** Tidied before validation, so blank lines do not count against the limits. */
    public CourseInput {
        outcomes = items(outcomes);
        requirements = items(requirements);
        audience = items(audience);
    }

    private static List<String> items(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        return raw.stream().filter(Objects::nonNull)
                .map(line -> clean(line.replaceAll("\\R", " ")))
                .filter(line -> !line.isEmpty())
                .distinct()
                .toList();
    }

    private static String clean(String text) {
        return PersianText.normalize(text.strip());
    }

    public CourseDetails toDetails() {
        return new CourseDetails(clean(title), topics.stream().distinct().sorted().toList(), type, level, tier,
                clean(description), outcomes, requirements, audience);
    }
}
