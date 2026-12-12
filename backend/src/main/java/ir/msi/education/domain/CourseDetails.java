package ir.msi.education.domain;

/** The part of a course its owner writes. */
public record CourseDetails(String title, String topic, CourseType type, CourseLevel level, String description) {
}
