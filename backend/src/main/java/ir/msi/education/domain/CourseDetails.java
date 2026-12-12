package ir.msi.education.domain;

import java.util.List;

/** The part of a course its owner writes. */
public record CourseDetails(String title, List<String> topics, CourseType type, CourseLevel level, String description) {
}
