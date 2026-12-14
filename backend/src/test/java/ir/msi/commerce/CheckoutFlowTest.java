package ir.msi.commerce;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.net.URI;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "msi.payment.gateway=mock")
class CheckoutFlowTest {

    private static final String CALLBACK = "/api/payments/saman/callback";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    /** A trip to the pretend bank: the order it belongs to and what the bank would post back. */
    private record Trip(String orderId, String token, String resNum) {
    }

    @Test
    void onlyAVerifiedPaymentGivesAccessAndItIsBookedOnce() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        TestBrowser stranger = signedIn(null);
        String video = "/api/learn/" + shop.course + "/lessons/" + shop.lesson + "/video";

        Trip trip = buy(buyer, shop.course);
        assertThat(order(buyer, trip)).contains("\"amountRial\":13200000", "\"payment\":\"PENDING\"");
        assertThat(stranger.get("/api/orders/" + trip.orderId).statusCode()).isEqualTo(404);

        // A made-up reference is refused by the bank and pays nothing.
        buyer.postFromBank(CALLBACK, "State=OK&ResNum=" + trip.resNum + "&RefNum=made-up-" + UUID.randomUUID());
        assertThat(order(buyer, trip)).contains("\"payment\":\"FAILED\"");
        assertThat(buyer.get(video).statusCode()).isEqualTo(404);

        // A later, real payment of the same attempt is still honoured. The price was fixed at order time.
        setPercentages(shop.owner, 3000, 1000);
        String form = pay(buyer, trip);
        // The bank's post may arrive twice at once.
        var first = CompletableFuture.supplyAsync(() -> callback(buyer, form));
        var second = CompletableFuture.supplyAsync(() -> callback(buyer, form));
        assertThat(first.join()).endsWith("/checkout/orders/" + trip.orderId);
        assertThat(second.join()).endsWith("/checkout/orders/" + trip.orderId);
        callback(buyer, form);

        assertThat(order(buyer, trip)).contains("\"amountRial\":13200000", "\"payment\":\"PAID\"");
        assertThat(buyer.get(video).statusCode()).isEqualTo(200);
        assertThat(buyer.get("/api/learn").body()).contains(shop.course);
        assertThat(ledger(trip)).isEqualTo("PLATFORM_FEE=2200000,SALE_RECEIPT=13200000,SELLER_OBLIGATION=11000000");
        assertThat(buyer.post("/api/courses/" + shop.course + "/orders", "").statusCode()).isEqualTo(409);
    }

    @Test
    void aBankReferencePaysOnceAndASecondPaymentIsHeldForReview() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        TestBrowser other = signedIn(null);
        Trip first = buy(buyer, shop.course);
        Trip twin = buy(buyer, shop.course);
        Trip theirs = buy(other, shop.course);

        // Two tabs, both paid, both posted back at once: one opens the course, the other waits for a person.
        String form = pay(buyer, first);
        String twinForm = pay(buyer, twin);
        var one = CompletableFuture.supplyAsync(() -> callback(buyer, form));
        var two = CompletableFuture.supplyAsync(() -> callback(buyer, twinForm));
        one.join();
        two.join();
        assertThat(order(buyer, first) + order(buyer, twin)).contains("\"payment\":\"PAID\"", "\"payment\":\"REVIEW\"");
        assertThat((ledger(first) + ledger(twin)).split("SALE_RECEIPT", -1)).hasSize(2);
        // The same reference for someone else's order.
        other.postFromBank(CALLBACK, form.replace(first.resNum, theirs.resNum));
        assertThat(order(other, theirs)).contains("\"payment\":\"PENDING\"");
    }

    @Test
    void cancellingPaysNothingAndALatePaymentWaitsForAPerson() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        Trip cancelled = buy(buyer, shop.course);
        buyer.postFromBank(CALLBACK, "State=CanceledByUser&ResNum=" + cancelled.resNum);
        assertThat(order(buyer, cancelled)).contains("\"payment\":\"FAILED\"");

        Trip late = buy(buyer, shop.course);
        jdbc.update("UPDATE commerce.purchase_order SET expires_at = now() - interval '1 minute' WHERE id = ?",
                UUID.fromString(late.orderId));
        callback(buyer, pay(buyer, late));
        assertThat(order(buyer, late)).contains("\"payment\":\"REVIEW\"");
        assertThat(buyer.post("/api/courses/" + shop.course + "/orders", "").statusCode()).isEqualTo(409);
        assertThat(buyer.get("/api/learn").body()).doesNotContain(shop.course);
    }

    @Test
    void thePublisherAndUnpricedOrArchivedCoursesCannotBeBought() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        String orders = "/api/courses/" + shop.course + "/orders";
        assertThat(shop.teacher.post(orders, "").statusCode()).isEqualTo(409);
        assertThat(new TestBrowser(port).post(orders, "").statusCode()).isEqualTo(401);
        jdbc.update("DELETE FROM marketplace.course_price WHERE course_id = ?", UUID.fromString(shop.course));
        assertThat(buyer.post(orders, "").statusCode()).isEqualTo(409);
        assertThat(shop.teacher.post("/api/courses/" + shop.course + "/archive", "").statusCode()).isEqualTo(204);
        assertThat(buyer.post(orders, "").statusCode()).isEqualTo(404);
    }

    private record Shop(TestBrowser owner, TestBrowser teacher, String course, String lesson) {
    }

    /** A published course for one million Toman, +10% adjustment and 20% commission. */
    private Shop shop() throws Exception {
        TestBrowser owner = signedIn("OWNER");
        TestBrowser teacher = signedIn(null);
        var created = teacher.post("/api/courses", """
                {"title":"For sale","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """);
        String course = created.body().split("\"")[3];
        teacher.addCover(course);
        String lesson = teacher.addLesson(course);
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);
        assertThat(owner.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);
        setPercentages(owner, 2000, 1000);
        assertThat(teacher.put("/api/courses/" + course + "/price", "{\"basePriceRial\":10000000}").statusCode())
                .isEqualTo(204);
        return new Shop(owner, teacher, course, lesson);
    }

    private void setPercentages(TestBrowser owner, int commission, int adjustment) throws Exception {
        assertThat(owner.put("/api/admin/pricing",
                "{\"commissionBps\":%d,\"adjustmentBps\":%d}".formatted(commission, adjustment)).statusCode())
                .isEqualTo(204);
    }

    private Trip buy(TestBrowser buyer, String course) throws Exception {
        var response = buyer.post("/api/courses/" + course + "/orders", "");
        assertThat(response.statusCode()).isEqualTo(201);
        String orderId = find(response.body(), "\"orderId\":\"([^\"]+)\"");
        String token = find(response.body(), "token=([0-9a-f-]+)");
        String resNum = find(buyer.get("/api/mock-gateway/" + token).body(), "\"resNum\":\"([^\"]+)\"");
        return new Trip(orderId, token, resNum);
    }

    /** Pays at the pretend bank and returns the form it would post to us. */
    private String pay(TestBrowser buyer, Trip trip) throws Exception {
        var response = buyer.post("/api/mock-gateway/" + trip.token + "/pay", "");
        assertThat(response.statusCode()).isEqualTo(200);
        return "State=OK&ResNum=" + trip.resNum + "&RefNum=" + find(response.body(), "\"RefNum\":\"([^\"]+)\"");
    }

    /** @return where the buyer is sent */
    private static String callback(TestBrowser buyer, String form) {
        try {
            var response = buyer.postFromBank(CALLBACK, form);
            assertThat(response.statusCode()).isEqualTo(303);
            return response.headers().firstValue("Location").map(URI::create).orElseThrow().toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String order(TestBrowser buyer, Trip trip) throws Exception {
        return buyer.get("/api/orders/" + trip.orderId).body();
    }

    private String ledger(Trip trip) {
        return String.join(",", jdbc.queryForList(
                "SELECT entry_type || '=' || amount_rial FROM payment_finance.ledger_entry WHERE order_id = ? ORDER BY 1",
                String.class, UUID.fromString(trip.orderId)));
    }

    private static String find(String text, String regex) {
        var match = Pattern.compile(regex).matcher(text);
        assertThat(match.find()).as(regex + " in " + text).isTrue();
        return match.group(1);
    }

    private TestBrowser signedIn(String role) throws Exception {
        var browser = new TestBrowser(port);
        String phone = "0937%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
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
