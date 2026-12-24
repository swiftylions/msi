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

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    public CourseSearch(String text, CourseType type, CourseLevel level, List<CourseTier> tiers,
            List<String> topics, Length length) {
        this(text, type, level, tiers, topics, length, Order.NEWEST);
    }

    /** How the results are listed; every order ends with the id so pages never overlap. */
    public enum Order {
        NEWEST(NEWEST_FIRST),
        OLDEST(Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))),
        TITLE(Sort.by(Sort.Order.asc("title"), Sort.Order.asc("id"))),
        /** Most students first; ranked by the marketplace, which knows the numbers. Ties: newest first. */
        POPULAR(NEWEST_FIRST),
        /** Best average rating first, then most ratings; unrated last. Ranked by the marketplace. */
        TOP_RATED(NEWEST_FIRST),
        /** Most hearts (favorites lists) first. Ranked by the marketplace. */
        MOST_LOVED(NEWEST_FIRST),
        /** Lowest price first; courses with no price yet last. Ranked by the marketplace, which owns prices. */
        PRICE_ASC(NEWEST_FIRST),
        /** Highest price first; courses with no price yet last. */
        PRICE_DESC(NEWEST_FIRST);

        final Sort sort;

        Order(Sort sort) {
            this.sort = sort;
        }

        /** True when the database cannot order it and the caller must. */
        public boolean isRanked() {
            return this != NEWEST && this != OLDEST && this != TITLE;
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
