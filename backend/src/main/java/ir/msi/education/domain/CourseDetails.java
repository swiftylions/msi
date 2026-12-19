package ir.msi.education.domain;

import java.util.List;

/**
 * The part of a course its owner writes.
 *
 * @param tier null while a draft has none yet
 * @param outcomes what the student learns, one item each; empty when not filled in
 * @param requirements what the student needs beforehand
 * @param audience who the course is for
 */
public record CourseDetails(String title, List<String> topics, CourseType type, CourseLevel level,
        CourseTier tier, String description,
        List<String> outcomes, List<String> requirements, List<String> audience) {
}
