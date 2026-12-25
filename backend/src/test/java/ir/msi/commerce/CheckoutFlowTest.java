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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"msi.payment.gateway=mock", "msi.payout.data-key=test-only-key"})
class CheckoutFlowTest {

    private static final String CALLBACK = "/api/payments/saman/callback";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ir.msi.commerce.application.RefundService finance;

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
        // Both sides are told once, even though the bank called back twice.
        assertThat(buyer.get("/api/notifications").body()).containsOnlyOnce("PURCHASE_COMPLETED");
        assertThat(shop.teacher.get("/api/notifications").body()).containsOnlyOnce("SALE_MADE");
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

    @Test
    void heldEarningsCannotBeWithdrawnAndARefundFillsTheDepositWalletWhichOnlyBuys() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        Trip trip = buy(buyer, shop.course);
        callback(buyer, pay(buyer, trip));

        assertThat(shop.teacher.get("/api/wallet").body()).contains("\"heldRial\":11000000", "\"availableRial\":0");
        assertThat(withdraw(shop.teacher, UUID.randomUUID(), 1_000_000).statusCode()).isEqualTo(409);

        String refund = "/api/admin/finance/sales/" + trip.orderId + "/refund";
        assertThat(signedIn("ADMIN").post(refund, "").statusCode()).isEqualTo(403);
        assertThat(buyer.post(refund, "").statusCode()).isEqualTo(403);
        assertThat(shop.owner.post(refund, "").statusCode()).isEqualTo(204);
        assertThat(shop.owner.post(refund, "").statusCode()).isEqualTo(409);

        assertThat(ledger(trip)).isEqualTo("FEE_REVERSAL=-2200000,OBLIGATION_REVERSAL=-11000000,PLATFORM_FEE=2200000,"
                + "RECEIPT_REVERSAL=-13200000,SALE_RECEIPT=13200000,SELLER_OBLIGATION=11000000");
        var trail = shop.owner.get("/api/admin/finance/sales/" + trip.orderId + "/ledger");
        assertThat(trail.statusCode()).isEqualTo(200);
        assertThat(trail.body()).contains("\"consistent\":true");
        assertThat(buyer.get("/api/admin/finance/sales/" + trip.orderId + "/ledger").statusCode()).isEqualTo(403);
        assertThat(order(buyer, trip)).contains("\"payment\":\"REFUNDED\"");
        assertThat(buyer.get("/api/learn").body()).doesNotContain(shop.course);
        assertThat(buyer.get("/api/wallet").body()).contains("\"depositRial\":13200000", "\"availableRial\":0");
        assertThat(shop.teacher.get("/api/wallet").body()).contains("\"heldRial\":0", "\"availableRial\":0");

        String again = "/api/courses/" + shop.course + "/wallet-purchase";
        var one = CompletableFuture.supplyAsync(() -> status(buyer, again));
        var two = CompletableFuture.supplyAsync(() -> status(buyer, again));
        assertThat(java.util.List.of(one.join(), two.join())).containsExactlyInAnyOrder(201, 409);
        assertThat(buyer.get("/api/wallet").body()).contains("\"depositRial\":0");
        assertThat(buyer.get("/api/learn").body()).contains(shop.course);
    }

    @Test
    void removingACourseForGoodPaysEveryBuyerBackFromTheSellerAndEndsAllAccess() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        Trip trip = buy(buyer, shop.course);
        callback(buyer, pay(buyer, trip));
        assertThat(buyer.get("/api/learn").body()).contains(shop.course);

        assertThat(shop.owner.delete("/api/admin/courses/" + shop.course).statusCode()).isEqualTo(204);

        assertThat(buyer.get("/api/wallet").body()).contains("\"depositRial\":13200000");
        assertThat(buyer.get("/api/learn").body()).doesNotContain(shop.course);
        assertThat(shop.teacher.get("/api/wallet").body()).contains("\"heldRial\":0");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM entitlement.entitlement WHERE course_id = ?",
                Integer.class, UUID.fromString(shop.course))).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM commerce.purchase_order WHERE id = ?", String.class,
                UUID.fromString(trip.orderId))).isEqualTo("REFUNDED");
    }

    @Test
    void chargingTheDepositWalletWithTheMockBankCreditsAtOnceAndHasACeiling() throws Exception {
        TestBrowser user = signedIn(null);
        assertThat(user.post("/api/wallet/topups", "{\"amountRial\":100000001}").statusCode()).isEqualTo(400);
        assertThat(user.post("/api/wallet/topups", "{\"amountRial\":0}").statusCode()).isEqualTo(400);
        assertThat(user.get("/api/wallet").body()).contains("\"depositRial\":0");

        // The mock bank pays by itself, through the same verify path: the wallet is credited at once, exactly once.
        var started = user.post("/api/wallet/topups", "{\"amountRial\":50000000}");
        assertThat(started.statusCode()).isEqualTo(201);
        assertThat(started.body()).contains("\"credited\":true");
        assertThat(user.get("/api/wallet").body()).contains("\"depositRial\":50000000");
    }

    @Test
    void onlyReleasedEarningsAreWithdrawnAndNeverMoreThanThereIs() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        Trip trip = buy(buyer, shop.course);
        callback(buyer, pay(buyer, trip));
        release(trip);

        assertThat(withdraw(shop.teacher, UUID.randomUUID(), 11_000_001).statusCode()).isEqualTo(409);
        assertThat(withdraw(shop.teacher, UUID.randomUUID(), -5).statusCode()).isEqualTo(400);
        // Two different requests at once, together more than there is.
        var one = CompletableFuture.supplyAsync(() -> withdrawStatus(shop.teacher, 7_000_000));
        var two = CompletableFuture.supplyAsync(() -> withdrawStatus(shop.teacher, 7_000_000));
        assertThat(java.util.List.of(one.join(), two.join())).containsExactlyInAnyOrder(201, 409);

        UUID request = UUID.randomUUID();
        assertThat(withdraw(shop.teacher, request, 1_000_000).statusCode()).isEqualTo(201);
        assertThat(withdraw(shop.teacher, request, 1_000_000).statusCode()).isEqualTo(201);
        assertThat(shop.teacher.get("/api/wallet").body())
                .contains("\"availableRial\":3000000", "\"ibanLast4\":\"0001\"")
                .doesNotContain(IBAN);
        assertThat(jdbc.queryForList("SELECT iban_enc FROM payment_finance.withdrawal", String.class))
                .noneMatch(value -> value.contains(IBAN));

        assertThat(shop.owner.get("/api/admin/finance/payouts").body()).contains(IBAN);
        String id = jdbc.queryForObject("SELECT id::text FROM payment_finance.withdrawal WHERE request_id = ?",
                String.class, request);
        String reject = "/api/admin/finance/payouts/" + id + "/reject";
        assertThat(shop.owner.post(reject, "{\"text\":\"wrong name\"}").statusCode()).isEqualTo(204);
        assertThat(shop.owner.post(reject, "{\"text\":\"wrong name\"}").statusCode()).isEqualTo(409);
        assertThat(shop.teacher.get("/api/wallet").body()).contains("\"availableRial\":4000000");

        // 7 million is paid out, 1 million only asked for, then the sale is refunded.
        String paid = jdbc.queryForObject("SELECT w.id::text FROM payment_finance.withdrawal w "
                + "JOIN payment_finance.seller_earning e ON e.seller_account_id = w.account_id "
                + "WHERE e.order_id = ? AND w.status = 'REQUESTED'", String.class, UUID.fromString(trip.orderId));
        assertThat(shop.owner.post("/api/admin/finance/payouts/" + paid + "/paid", "{\"text\":\"ref-1\"}")
                .statusCode()).isEqualTo(204);
        UUID open = UUID.randomUUID();
        assertThat(withdraw(shop.teacher, open, 1_000_000).statusCode()).isEqualTo(201);
        // The open request is dropped, and the seller owes what was already paid.
        assertThat(shop.owner.post("/api/admin/finance/sales/" + trip.orderId + "/refund", "").statusCode())
                .isEqualTo(204);
        assertThat(shop.teacher.get("/api/wallet").body()).contains("\"availableRial\":-7000000");
        assertThat(jdbc.queryForObject("SELECT status FROM payment_finance.withdrawal WHERE request_id = ?",
                String.class, open)).isEqualTo("REJECTED");
    }

    @Test
    void aSecondPaymentIsReturnedOnceAndASuspendedSellersHeldSaleIsRefunded() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        Trip first = buy(buyer, shop.course);
        Trip twin = buy(buyer, shop.course);
        callback(buyer, pay(buyer, first));
        callback(buyer, pay(buyer, twin));

        String attempt = twin.resNum;
        assertThat(shop.owner.get("/api/admin/finance/review").body()).contains(attempt, "DUPLICATE");
        String give = "/api/admin/finance/review/" + attempt + "/return";
        assertThat(shop.owner.post(give, "").statusCode()).isEqualTo(204);
        assertThat(shop.owner.post(give, "").statusCode()).isEqualTo(409);
        assertThat(buyer.get("/api/wallet").body()).contains("\"depositRial\":13200000");

        jdbc.update("UPDATE identity.user_account SET status = 'SUSPENDED' WHERE id = "
                + "(SELECT seller_account_id FROM commerce.purchase_order WHERE id = ?)",
                UUID.fromString(first.orderId));
        finance.refundSuspendedSellers();
        assertThat(order(buyer, first)).contains("\"payment\":\"REFUNDED\"");
        assertThat(buyer.get("/api/wallet").body()).contains("\"depositRial\":26400000");
    }

    @Test
    void theFinanceReportsAddUpFromTheLedgerAndAreForTheOwnerOnly() throws Exception {
        Shop shop = shop();
        TestBrowser buyer = signedIn(null);
        String reports = "/api/admin/finance/reports/";
        String daily = reports + "daily?days=1";
        for (String path : java.util.List.of("daily", "liability", "orders", "refunds", "sellers", "ledger", "withdrawals")) {
            assertThat(signedIn("ADMIN").get(reports + path).statusCode()).isEqualTo(403);
            assertThat(buyer.get(reports + path).statusCode()).isEqualTo(403);
            assertThat(shop.owner.get(reports + path).statusCode()).isEqualTo(200);
        }
        long[] before = days(shop.owner.get(daily).body());

        Trip trip = buy(buyer, shop.course);
        callback(buyer, pay(buyer, trip));
        UUID order = UUID.fromString(trip.orderId);
        long receipt = booked(order, "SALE_RECEIPT");
        long fee = booked(order, "PLATFORM_FEE");
        long obligation = booked(order, "SELLER_OBLIGATION");

        long[] sold = days(shop.owner.get(daily).body());
        assertThat(sold[0] - before[0]).isEqualTo(1);
        assertThat(sold[1] - before[1]).isEqualTo(receipt);
        assertThat(sold[4] - before[4]).isEqualTo(fee);
        assertThat(sold[5] - before[5]).isEqualTo(obligation);
        assertThat(fee + obligation).isEqualTo(receipt);
        assertThat(shop.owner.get(reports + "orders?status=PAID").body()).contains(trip.orderId);
        assertThat(shop.owner.get(reports + "orders?status=REFUNDED").body()).doesNotContain(trip.orderId);
        assertThat(shop.owner.get(reports + "orders?status=NOPE").statusCode()).isEqualTo(400);
        assertThat(shop.owner.get(reports + "ledger?type=NOPE").statusCode()).isEqualTo(400);
        assertThat(shop.owner.get(reports + "ledger?type=SALE_RECEIPT").body()).contains(trip.orderId);
        assertThat(shop.owner.get(reports + "sellers").body()).contains("\"availableRial\"");
        long owed = field(shop.owner.get(reports + "liability").body(), "owedToSellersRial");

        assertThat(shop.owner.post("/api/admin/finance/sales/" + trip.orderId + "/refund", "").statusCode()).isEqualTo(204);
        long[] refunded = days(shop.owner.get(daily).body());
        assertThat(refunded[3] - before[3]).isEqualTo(receipt);
        assertThat(refunded[1] - before[1]).isEqualTo(receipt);
        // The reversed sale leaves nothing for the site or the seller.
        assertThat(refunded[4] - before[4]).isZero();
        assertThat(refunded[5] - before[5]).isZero();
        assertThat(shop.owner.get(reports + "refunds").body()).contains(trip.orderId);
        assertThat(shop.owner.get(reports + "orders?status=REFUNDED").body()).contains(trip.orderId);
        assertThat(field(shop.owner.get(reports + "liability").body(), "owedToSellersRial")).isEqualTo(owed - obligation);
    }

    private long booked(UUID order, String type) {
        return jdbc.queryForObject("SELECT amount_rial FROM payment_finance.ledger_entry WHERE order_id = ? AND entry_type = ?",
                Long.class, order, type);
    }

    /** Sums of orders, gross, refund count, refunds, platform and seller over every day in the report. */
    private static long[] days(String body) {
        String[] fields = {"orders", "grossRial", "refundCount", "refundRial", "platformRial", "sellerRial"};
        long[] sums = new long[fields.length];
        for (int i = 0; i < fields.length; i++) {
            var match = Pattern.compile("\"" + fields[i] + "\":(-?\\d+)").matcher(body);
            while (match.find()) {
                sums[i] += Long.parseLong(match.group(1));
            }
        }
        return sums;
    }

    private static long field(String body, String name) {
        return Long.parseLong(find(body, "\"" + name + "\":(-?\\d+)"));
    }

    private static final String IBAN = "IR430120000000000000000001";

    private void release(Trip trip) {
        jdbc.update("UPDATE payment_finance.seller_earning SET available_at = now() - interval '1 second' "
                + "WHERE order_id = ?", UUID.fromString(trip.orderId));
    }

    private static java.net.http.HttpResponse<String> withdraw(TestBrowser seller, UUID request, long amount)
            throws Exception {
        return seller.post("/api/wallet/withdrawals",
                "{\"requestId\":\"%s\",\"amountRial\":%d,\"iban\":\"%s\",\"holderName\":\"Seller Name\"}"
                        .formatted(request, amount, IBAN));
    }

    private static int withdrawStatus(TestBrowser seller, long amount) {
        try {
            return withdraw(seller, UUID.randomUUID(), amount).statusCode();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static int status(TestBrowser browser, String path) {
        try {
            return browser.post(path, "").statusCode();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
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
