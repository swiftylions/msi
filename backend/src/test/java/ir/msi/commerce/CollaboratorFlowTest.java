package ir.msi.commerce;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"msi.payment.gateway=mock", "msi.payout.data-key=test-only-key"})
class CollaboratorFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void ownerSharesTheSellersPartAndEveryoneIsPaidAndRefundedExactly() throws Exception {
        TestBrowser siteOwner = signedIn("OWNER");
        TestBrowser teacher = signedIn(null);
        TestBrowser first = signedIn(null);
        TestBrowser second = signedIn(null);
        TestBrowser stranger = signedIn(null);
        String teacherName = username(teacher);
        String firstName = username(first);
        String secondName = username(second);

        String course = teacher.post("/api/courses", """
                {"title":"Shared course","topics":["مسترینگ"],"type":"SHORT","level":"BEGINNER","tier":"GOLD","description":"text"}
                """).body().split("\"")[3];
        teacher.addCover(course);
        teacher.addLesson(course);
        String path = "/api/courses/" + course + "/collaborators";

        // Search by id or by name; too short a text, or yourself, finds nothing.
        assertThat(teacher.get("/api/collaborators/search?q=" + firstName).body()).contains(firstName);
        assertThat(teacher.get("/api/collaborators/search?q=Teacher").body()).contains("\"displayName\":\"Teacher\"")
                .doesNotContain("\"username\":\"" + teacherName + "\"");
        assertThat(teacher.get("/api/collaborators/search?q=a").body()).isEqualTo("[]");
        assertThat(teacher.get("/api/collaborators/search?q=" + teacherName).body()).doesNotContain("\"username\":\"" + teacherName + "\"");
        assertThat(new TestBrowser(port).get("/api/collaborators/search?q=" + firstName).statusCode()).isIn(401, 403);

        // The rules of the split.
        assertThat(teacher.put(path, list(teacherName, 1000)).statusCode()).as("not yourself").isEqualTo(422);
        assertThat(teacher.put(path, list("nobodyhere", 1000)).statusCode()).as("must be a real account").isEqualTo(422);
        assertThat(teacher.put(path, list(firstName, 5000, secondName, 5000)).statusCode()).as("owner keeps a part").isEqualTo(422);
        assertThat(teacher.put(path, list(firstName, 3000, firstName, 1000)).statusCode()).as("not twice").isEqualTo(422);
        assertThat(teacher.put(path, list(firstName, 0)).statusCode()).isEqualTo(400);
        assertThat(teacher.put(path, list("a1", 100, "a2", 100, "a3", 100, "a4", 100, "a5", 100)).statusCode())
                .as("at most four").isEqualTo(422);
        assertThat(stranger.put(path, list(firstName, 1000)).statusCode()).as("only the owner").isEqualTo(404);

        assertThat(teacher.put(path, list(firstName, 3000, secondName, 2000)).statusCode()).isEqualTo(204);
        assertThat(teacher.get(path).body()).contains("\"ownerShareBp\":5000", "\"editable\":true", "PENDING");
        assertThat(first.get("/api/notifications").body()).contains("COLLAB_INVITE", course);
        assertThat(first.get("/api/collaborations").body()).contains("Shared course", "\"shareBp\":3000", "PENDING");

        // The course cannot be sent until everyone has answered; a decline removes the person.
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(422);
        assertThat(first.put("/api/collaborations/" + course, "{\"accept\":true}").statusCode()).isEqualTo(204);
        assertThat(second.put("/api/collaborations/" + course, "{\"accept\":false}").statusCode()).isEqualTo(204);
        assertThat(stranger.put("/api/collaborations/" + course, "{\"accept\":true}").statusCode()).isEqualTo(404);
        assertThat(teacher.get(path).body()).contains("\"ownerShareBp\":7000").doesNotContain(secondName);

        // Asking again, with a changed part, asks again; someone unchanged keeps their answer.
        assertThat(teacher.put(path, list(firstName, 3000, secondName, 2000)).statusCode()).isEqualTo(204);
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(422);
        assertThat(second.put("/api/collaborations/" + course, "{\"accept\":true}").statusCode()).isEqualTo(204);
        assertThat(teacher.get(path).body()).doesNotContain("PENDING");
        assertThat(teacher.post("/api/my-courses/" + course + "/submit", "{}").statusCode()).isEqualTo(204);

        // Sent for review: the split is locked for everyone.
        assertThat(teacher.put(path, list(firstName, 1000)).statusCode()).isEqualTo(409);
        assertThat(first.delete("/api/collaborations/" + course).statusCode()).isEqualTo(409);
        assertThat(teacher.get(path).body()).contains("\"editable\":false");

        assertThat(siteOwner.post("/api/admin/reviews/" + course + "/approve", "").statusCode()).isEqualTo(204);
        assertThat(teacher.put(path, list(firstName, 1000)).statusCode()).as("and after approval").isEqualTo(409);
        assertThat(new TestBrowser(port).get("/api/catalog/" + course + "/collaborators").body())
                .contains(firstName, secondName).doesNotContain(teacherName);
        assertThat(new TestBrowser(port).get("/api/profiles/" + firstName + "/courses").body()).contains(course);

        // A sale: the seller's part is 11,000,000 rial; the owner keeps 50%, 30% and 20% go to the others.
        assertThat(siteOwner.put("/api/admin/pricing", "{\"commissionBps\":2000,\"adjustmentBps\":1000}").statusCode())
                .isEqualTo(204);
        assertThat(teacher.put("/api/courses/" + course + "/price", "{\"basePriceRial\":10000000}").statusCode())
                .isEqualTo(204);
        TestBrowser buyer = signedIn(null);
        var ordered = buyer.post("/api/courses/" + course + "/orders", "");
        assertThat(ordered.statusCode()).isEqualTo(201);
        String orderId = find(ordered.body(), "\"orderId\":\"([^\"]+)\"");
        String token = find(ordered.body(), "token=([0-9a-f-]+)");
        String resNum = find(buyer.get("/api/mock-gateway/" + token).body(), "\"resNum\":\"([^\"]+)\"");
        var paid = buyer.post("/api/mock-gateway/" + token + "/pay", "");
        String form = "State=OK&ResNum=" + resNum + "&RefNum=" + find(paid.body(), "\"RefNum\":\"([^\"]+)\"");
        assertThat(buyer.postFromBank("/api/payments/saman/callback", form).statusCode()).isEqualTo(303);

        assertThat(teacher.get("/api/wallet").body()).contains("\"heldRial\":5500000");
        assertThat(first.get("/api/wallet").body()).contains("\"heldRial\":3300000");
        assertThat(second.get("/api/wallet").body()).contains("\"heldRial\":2200000");
        assertThat(first.get("/api/notifications").body()).contains("SALE_MADE");
        UUID order = UUID.fromString(orderId);
        assertThat(count(order, "SELLER_OBLIGATION")).isEqualTo(3);
        assertThat(sum(order, "SELLER_OBLIGATION")).isEqualTo(11_000_000);
        assertThat(sum(order, "SALE_RECEIPT")).isEqualTo(sum(order, "SELLER_OBLIGATION") + sum(order, "PLATFORM_FEE"));

        // A refund takes it back from all three, each exactly once.
        assertThat(siteOwner.post("/api/admin/finance/sales/" + orderId + "/refund", "").statusCode()).isEqualTo(204);
        for (TestBrowser person : new TestBrowser[] {teacher, first, second}) {
            assertThat(person.get("/api/wallet").body()).contains("\"heldRial\":0");
        }
        assertThat(count(order, "OBLIGATION_REVERSAL")).isEqualTo(3);
        assertThat(sum(order, "SELLER_OBLIGATION") + sum(order, "OBLIGATION_REVERSAL")).isZero();
        assertThat(sum(order, "SALE_RECEIPT") + sum(order, "RECEIPT_REVERSAL")).isZero();
    }

    private long count(UUID order, String type) {
        return jdbc.queryForObject("SELECT count(*) FROM payment_finance.ledger_entry WHERE order_id = ? AND entry_type = ?",
                Long.class, order, type);
    }

    private long sum(UUID order, String type) {
        return jdbc.queryForObject("SELECT coalesce(sum(amount_rial), 0) FROM payment_finance.ledger_entry "
                + "WHERE order_id = ? AND entry_type = ?", Long.class, order, type);
    }

    /** {"collaborators":[{"username":"a","shareBp":1}, ...]} from name, part, name, part... */
    private static String list(Object... pairs) {
        StringBuilder body = new StringBuilder("{\"collaborators\":[");
        for (int i = 0; i < pairs.length; i += 2) {
            body.append(i == 0 ? "" : ",").append("{\"username\":\"").append(pairs[i]).append("\",\"shareBp\":")
                    .append(pairs[i + 1]).append('}');
        }
        return body.append("]}").toString();
    }

    private static String username(TestBrowser browser) throws Exception {
        browser.ensureProfile();
        return find(browser.get("/api/profile").body(), "\"username\":\"([^\"]+)\"");
    }

    private static String find(String text, String regex) {
        var match = Pattern.compile(regex).matcher(text);
        assertThat(match.find()).as(regex + " in " + text).isTrue();
        return match.group(1);
    }

    private TestBrowser signedIn(String role) throws Exception {
        var browser = new TestBrowser(port);
        String phone = "0936%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        assertThat(browser.post("/api/auth/register", credentials).statusCode()).isEqualTo(201);
        if (role != null) {
            jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?", role, "+98" + phone.substring(1));
        }
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
