package ir.msi.marketplace.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RatingScoreTest {

    @Test
    void manyGoodRatingsBeatOneperfectRating() {
        assertThat(RatingService.satisfaction(4.8, 200)).isGreaterThan(RatingService.satisfaction(5.0, 1));
    }

    @Test
    void moreRatingsAtTheSameAverageScoreHigher() {
        assertThat(RatingService.satisfaction(4.5, 50)).isGreaterThan(RatingService.satisfaction(4.5, 5));
    }

    @Test
    void higherAverageScoresHigherAtTheSameCount() {
        assertThat(RatingService.satisfaction(4.6, 30)).isGreaterThan(RatingService.satisfaction(3.2, 30));
    }
}
