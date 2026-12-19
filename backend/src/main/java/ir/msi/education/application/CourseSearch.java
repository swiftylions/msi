package ir.msi.education.application;

import ir.msi.education.domain.CourseLevel;
import ir.msi.education.domain.CourseTier;
import ir.msi.education.domain.CourseType;
import java.util.List;
import org.springframework.data.domain.Sort;

/**
 * What a visitor asked for. Values of one filter are alternatives; different filters must all match.
 * An empty list or null means the filter is off.
 */
public record CourseSearch(String text, CourseType type, CourseLevel level, List<CourseTier> tiers,
        List<String> topics, Length length, Order order) {

    public CourseSearch(String text, CourseType type, CourseLevel level, List<CourseTier> tiers,
            List<String> topics, Length length) {
        this(text, type, level, tiers, topics, length, Order.NEWEST);
    }

    /** How the results are listed; every order ends with the id so pages never overlap. */
    public enum Order {
        NEWEST(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))),
        OLDEST(Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))),
        TITLE(Sort.by(Sort.Order.asc("title"), Sort.Order.asc("id")));

        final Sort sort;

        Order(Sort sort) {
            this.sort = sort;
        }
    }

    /** Total length of the videos, from {@code minSeconds} up to but not including {@code maxSeconds}. */
    public enum Length {
        UNDER_1H(0, 3600),
        FROM_1H_TO_3H(3600, 10_800),
        FROM_3H_TO_10H(10_800, 36_000),
        OVER_10H(36_000, Integer.MAX_VALUE);

        final long minSeconds;
        final long maxSeconds;

        Length(long minSeconds, long maxSeconds) {
            this.minSeconds = minSeconds;
            this.maxSeconds = maxSeconds;
        }
    }
}
