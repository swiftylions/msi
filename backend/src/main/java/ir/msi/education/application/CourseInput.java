package ir.msi.education.application;

import ir.msi.education.domain.CourseDetails;
import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Validated course fields, shared by the owner's editor and the reviewer's corrections. */
public record CourseInput(@NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 60) String topic,
        @NotNull CourseType type, @NotNull CourseLevel level, @NotNull @Size(max = 5000) String description) {

    public CourseDetails toDetails() {
        return new CourseDetails(title.strip(), topic.strip(), type, level, description.strip());
    }
}
