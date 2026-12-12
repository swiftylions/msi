package ir.msi.education.domain;

import java.util.List;

/**
 * The part of a course its owner writes.
 *
 * @param tier null while a draft has none yet
 */
public record CourseDetails(String title, List<String> topics, CourseType type, CourseLevel level,
        CourseTier tier, String description) {
}
