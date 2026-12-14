package ir.msi.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import ir.msi.marketplace.domain.Quote;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PricingFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    /** The owner's own example, in Rial: one million Toman, +10% adjustment, 20% commission. */
    @Test
    void commissionIsAddedOnTopOfTheAdjustedPrice() {
        assertThat(Quote.of(10_000_000, 1_000, 2_000))
                .isEqualTo(new Quote(10_000_000, 1_000, 2_000, 11_000_000, 2_200_000, 13_200_000));
        // Fractions of a Rial are dropped.
        assertThat(Quote.of(3, 0, 3_333).finalPriceRial()).isEqualTo(3);
    }

    @Test
    void onlyTheSiteOwnerSetsPercentagesAndOnlyThePublisherSetsThePrice() throws Exception {
        TestBrowser owner = signedIn("OWNER");
        TestBrowser admin = signedIn("ADMIN");
        TestBrowser teacher = signedIn(null);
        TestBrowser stranger = signedIn(null);
        var created = teacher.post("/api/courses", """
                {"title":"Priced","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        String price = "/api/courses/" + course + "/price";

        String percentages = "{\"commissionBps\":2000,\"adjustmentBps\":1000}";
        assertThat(admin.put("/api/admin/pricing", percentages).statusCode()).isEqualTo(403);
        assertThat(teacher.put("/api/admin/pricing", percentages).statusCode()).isEqualTo(403);
        assertThat(owner.put("/api/admin/pricing", "{\"commissionBps\":-1,\"adjustmentBps\":0}").statusCode())
                .isEqualTo(400);
        assertThat(owner.put("/api/admin/pricing", percentages).statusCode()).isEqualTo(204);
        assertThat(admin.get("/api/admin/pricing").body()).contains("\"commissionBps\":2000");

        assertThat(stranger.put(price, "{\"basePriceRial\":10000000}").statusCode()).isEqualTo(404);
        assertThat(teacher.put(price, "{\"basePriceRial\":0}").statusCode()).isEqualTo(400);
        assertThat(teacher.put(price, "{\"basePriceRial\":10000000}").statusCode()).isEqualTo(204);
        assertThat(teacher.get(price).body()).contains("\"finalPriceRial\":13200000");
        assertThat(teacher.get("/api/pricing/quote?basePriceRial=20000000").body())
                .contains("\"finalPriceRial\":26400000");
    }

    private TestBrowser signedIn(String role) throws Exception {
        var browser = new TestBrowser(port);
        String phone = "0935%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?",
                    role, "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
