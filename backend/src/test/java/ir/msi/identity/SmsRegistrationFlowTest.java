package ir.msi.identity;

import static org.assertj.core.api.Assertions.assertThat;

import ir.msi.TestBrowser;
import ir.msi.identity.infrastructure.FakeSmsSender;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "msi.sms.required=true")
class SmsRegistrationFlowTest {

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    FakeSmsSender sms;

    private String local() {
        return "0935%07d".formatted(ThreadLocalRandom.current().nextInt(10_000_000));
    }

    private static String e164(String local) {
        return "+98" + local.substring(1);
    }

    private String codeSentTo(String local) {
        var sent = sms.sent.stream().filter(s -> s.phone().equals(e164(local))).toList();
        assertThat(sent).isNotEmpty();
        Matcher m = Pattern.compile("\\b(\\d{5})\\b").matcher(sent.getLast().text());
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    private void passTheWait(String local) {
        jdbc.update("UPDATE identity.phone_verification SET created_at = created_at - interval '3 minutes' "
                + "WHERE phone = ?", e164(local));
    }

    private static String body(String phone, String code) {
        return "{\"phone\":\"%s\",\"password\":\"a-good-password\",\"code\":\"%s\"}".formatted(phone, code);
    }

    @Test
    void aPhoneNeedsItsCodeBeforeRegistering() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = local();
        assertThat(browser.post("/api/auth/register", body(phone, "")).statusCode()).isEqualTo(422);

        var sent = browser.post("/api/auth/register/code", "{\"phone\":\"" + phone + "\"}");
        assertThat(sent.statusCode()).isEqualTo(200);
        assertThat(sent.body()).contains("\"retryAfterSeconds\":120");
        String code = codeSentTo(phone);
        // The last line is what lets the phone read the code by itself.
        assertThat(sms.sent.getLast().text()).endsWith("@localhost #" + code);

        String wrong = code.equals("00000") ? "11111" : "00000";
        assertThat(browser.post("/api/auth/register", body(phone, wrong)).statusCode()).isEqualTo(422);
        assertThat(browser.post("/api/auth/register", body(phone, code)).statusCode()).isEqualTo(201);
        assertThat(jdbc.queryForObject("SELECT phone_verified_at IS NOT NULL FROM identity.user_account WHERE phone = ?",
                Boolean.class, e164(phone))).isTrue();
        // The code is used up, and the number is taken.
        assertThat(browser.post("/api/auth/register", body(phone, code)).statusCode()).isEqualTo(409);
        assertThat(browser.post("/api/auth/register/code", "{\"phone\":\"" + phone + "\"}").statusCode()).isEqualTo(409);
        // Only a hash is kept, never the code itself.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM identity.phone_verification WHERE phone = ? "
                + "AND code_hash = ?", Integer.class, e164(phone), code)).isZero();
    }

    @Test
    void twoCodesInTwelveHoursAndTwoMinutesApart() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = local();
        String ask = "{\"phone\":\"" + phone + "\"}";
        assertThat(browser.post("/api/auth/register/code", ask).statusCode()).isEqualTo(200);

        var tooSoon = browser.post("/api/auth/register/code", ask);
        assertThat(tooSoon.statusCode()).isEqualTo(429);
        assertThat(tooSoon.body()).contains("\"reason\":\"COOLDOWN\"");
        assertThat(sms.sent.stream().filter(s -> s.phone().equals(e164(phone))).count()).isEqualTo(1);

        passTheWait(phone);
        assertThat(browser.post("/api/auth/register/code", ask).statusCode()).isEqualTo(200);
        passTheWait(phone);
        var third = browser.post("/api/auth/register/code", ask);
        assertThat(third.statusCode()).isEqualTo(429);
        assertThat(third.body()).contains("\"reason\":\"LIMIT\"");
        assertThat(sms.sent.stream().filter(s -> s.phone().equals(e164(phone))).count()).isEqualTo(2);
        // The newest code is the one that works.
        String code = codeSentTo(phone);
        assertThat(browser.post("/api/auth/register", body(phone, code)).statusCode()).isEqualTo(201);
    }

    @Test
    void aFailedSendDoesNotUseUpTheTurn() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = local();
        String ask = "{\"phone\":\"" + phone + "\"}";
        sms.failing = true;
        try {
            assertThat(browser.post("/api/auth/register/code", ask).statusCode()).isEqualTo(503);
        } finally {
            sms.failing = false;
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM identity.phone_verification WHERE phone = ?",
                Integer.class, e164(phone))).isZero();
        assertThat(browser.post("/api/auth/register/code", ask).statusCode()).isEqualTo(200);
    }

    @Test
    void fiveWrongTriesKillTheCode() throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = local();
        browser.post("/api/auth/register/code", "{\"phone\":\"" + phone + "\"}");
        String code = codeSentTo(phone);
        String wrong = code.equals("00000") ? "11111" : "00000";
        for (int i = 0; i < 5; i++) {
            assertThat(browser.post("/api/auth/register", body(phone, wrong)).statusCode()).isEqualTo(422);
        }
        assertThat(browser.post("/api/auth/register", body(phone, code)).statusCode()).isEqualTo(422);
    }

    @Test
    void theOwnerEditsTheTextButNeverWithoutItsCode() throws Exception {
        TestBrowser owner = staff("OWNER");
        TestBrowser admin = staff("ADMIN");
        assertThat(admin.get("/api/admin/sms-text").statusCode()).isEqualTo(403);
        assertThat(owner.get("/api/admin/sms-text").body()).contains("\"autofill\":true", "{code}");

        assertThat(owner.put("/api/admin/sms-text", "{\"body\":\"no code here\"}").statusCode()).isEqualTo(422);
        assertThat(owner.put("/api/admin/sms-text", "{\"body\":\"{code} {phone}\"}").statusCode()).isEqualTo(422);
        assertThat(owner.put("/api/admin/sms-text", "{\"body\":\"   \"}").statusCode()).isEqualTo(422);
        try {
            assertThat(owner.put("/api/admin/sms-text", "{\"body\":\"Your code: {code}\"}").statusCode()).isEqualTo(204);
            assertThat(owner.get("/api/admin/sms-text").body()).contains("\"autofill\":false");
            TestBrowser browser = new TestBrowser(port);
            String phone = local();
            browser.post("/api/auth/register/code", "{\"phone\":\"" + phone + "\"}");
            assertThat(sms.sent.getLast().text()).startsWith("Your code: ").matches("Your code: \\d{5}");
        } finally {
            jdbc.update("UPDATE identity.sms_text SET body = E'کد تأیید مدرسه موسیقی ایران: {code}\\n\\n@{domain} #{code}' "
                    + "WHERE name = 'VERIFY'");
        }
    }

    private TestBrowser staff(String role) throws Exception {
        TestBrowser browser = new TestBrowser(port);
        String phone = local();
        String credentials = "{\"phone\":\"%s\",\"password\":\"a-good-password\"}".formatted(phone);
        browser.post("/api/auth/register/code", "{\"phone\":\"" + phone + "\"}");
        assertThat(browser.post("/api/auth/register", body(phone, codeSentTo(phone))).statusCode()).isEqualTo(201);
        jdbc.update("UPDATE identity.user_account SET staff_role = ? WHERE phone = ?", role, e164(phone));
        assertThat(browser.post("/api/auth/login", credentials).statusCode()).isEqualTo(204);
        return browser;
    }
}
