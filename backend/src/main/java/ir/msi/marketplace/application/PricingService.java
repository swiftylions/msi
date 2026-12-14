package ir.msi.marketplace.application;

import ir.msi.education.application.CourseService;
import ir.msi.marketplace.domain.CoursePrice;
import ir.msi.marketplace.domain.PriceSetting;
import ir.msi.marketplace.domain.Quote;
import ir.msi.marketplace.infrastructure.CoursePriceRepository;
import ir.msi.marketplace.infrastructure.PriceSettingRepository;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * The only place a price is worked out. Current prices are never stored: they follow the settings of the moment, and
 * an order keeps its own copy.
 */
@Service
@Transactional
public class PricingService {

    public record Settings(int commissionBps, int adjustmentBps) {
    }

    /** @param quote null until the publisher sets a price and the site owner sets the percentages */
    public record CoursePricing(Long basePriceRial, Quote quote) {
    }

    private final CoursePriceRepository prices;
    private final PriceSettingRepository settings;
    private final CourseService courses;

    PricingService(CoursePriceRepository prices, PriceSettingRepository settings, CourseService courses) {
        this.prices = prices;
        this.settings = settings;
        this.courses = courses;
    }

    @Transactional(readOnly = true)
    public Optional<Settings> settings() {
        return settings.findFirstByOrderByChangedAtDescIdDesc()
                .map(s -> new Settings(s.getCommissionBps(), s.getAdjustmentBps()));
    }

    public void changeSettings(UUID ownerId, Settings wanted) {
        settings.save(new PriceSetting(wanted.commissionBps(), wanted.adjustmentBps(), ownerId));
    }

    /** What a base price would come to today. */
    @Transactional(readOnly = true)
    public Optional<Quote> quote(long basePriceRial) {
        return settings().map(s -> Quote.of(basePriceRial, s.adjustmentBps(), s.commissionBps()));
    }

    /** Today's price of a course, if it has one. */
    @Transactional(readOnly = true)
    public Optional<Quote> current(UUID courseId) {
        return prices.findById(courseId).flatMap(p -> quote(p.getBasePriceRial()));
    }

    /** Today's final price of each priced course among these. */
    @Transactional(readOnly = true)
    public Map<UUID, Long> finalPrices(Collection<UUID> courseIds) {
        return settings()
                .map(s -> prices.findAllById(courseIds).stream()
                        .collect(Collectors.toMap(CoursePrice::getCourseId,
                                p -> Quote.of(p.getBasePriceRial(), s.adjustmentBps(), s.commissionBps())
                                        .finalPriceRial())))
                .orElseGet(Map::of);
    }

    @Transactional(readOnly = true)
    public CoursePricing ownedPricing(UUID ownerId, UUID courseId) {
        courses.owned(ownerId, courseId);
        return new CoursePricing(prices.findById(courseId).map(CoursePrice::getBasePriceRial).orElse(null),
                current(courseId).orElse(null));
    }

    /**
     * The publisher may change the price at any time, also while the course is published: it is not part of what is
     * reviewed, and past orders keep their own copy.
     */
    public void setPrice(UUID ownerId, UUID courseId, long basePriceRial) {
        if (courses.owned(ownerId, courseId).isSuspended()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is suspended");
        }
        prices.findById(courseId).ifPresentOrElse(
                p -> p.change(basePriceRial),
                () -> prices.save(new CoursePrice(courseId, basePriceRial)));
    }
}
