package ir.msi.identity.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Five-digit codes sent by SMS to confirm a phone number. Only a hash is stored; the limits are per phone number. */
@Service
@Transactional
public class PhoneVerificationService {

    private static final Logger log = LoggerFactory.getLogger(PhoneVerificationService.class);

    /** Why a code was not sent. {@code retryAfterSeconds} is how long until a new one may be asked for. */
    public static class RateLimited extends RuntimeException {

        private final String reason;
        private final long retryAfterSeconds;

        RateLimited(String reason, long retryAfterSeconds) {
            super(reason);
            this.reason = reason;
            this.retryAfterSeconds = retryAfterSeconds;
        }

        /** COOLDOWN (too soon after the last one) or LIMIT (too many in the window). */
        public String reason() {
            return reason;
        }

        public long retryAfterSeconds() {
            return retryAfterSeconds;
        }
    }

    private final JdbcClient jdbc;
    private final SmsSender sender;
    private final SmsTextService texts;
    private final Duration ttl;
    private final int maxAttempts;
    private final int maxRequests;
    private final Duration window;
    private final Duration cooldown;
    private final SecureRandom random = new SecureRandom();

    PhoneVerificationService(JdbcClient jdbc, SmsSender sender, SmsTextService texts,
            @Value("${msi.sms.code-ttl}") Duration ttl, @Value("${msi.sms.max-attempts}") int maxAttempts,
            @Value("${msi.sms.max-requests}") int maxRequests, @Value("${msi.sms.window}") Duration window,
            @Value("${msi.sms.cooldown}") Duration cooldown) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.texts = texts;
        this.ttl = ttl;
        this.maxAttempts = maxAttempts;
        this.maxRequests = maxRequests;
        this.window = window;
        this.cooldown = cooldown;
    }

    /** Sends a new code. A failed send is rolled back, so it does not use up the person's turns. */
    public Duration request(String phone) {
        lock(phone);
        Instant now = Instant.now();
        Instant since = now.minus(window);
        var recent = jdbc.sql("SELECT created_at FROM identity.phone_verification WHERE phone = :p AND created_at > :s "
                + "ORDER BY created_at").param("p", phone).param("s", java.sql.Timestamp.from(since))
                .query((rs, n) -> rs.getTimestamp("created_at").toInstant()).list();
        if (!recent.isEmpty()) {
            Instant last = recent.getLast();
            if (last.plus(cooldown).isAfter(now)) {
                throw new RateLimited("COOLDOWN", Duration.between(now, last.plus(cooldown)).toSeconds() + 1);
            }
        }
        if (recent.size() >= maxRequests) {
            // The oldest one in the window leaves it first.
            Instant free = recent.get(recent.size() - maxRequests).plus(window);
            throw new RateLimited("LIMIT", Duration.between(now, free).toSeconds() + 1);
        }
        String code = "%05d".formatted(random.nextInt(100_000));
        jdbc.sql("INSERT INTO identity.phone_verification (id, phone, code_hash, created_at, expires_at) "
                + "VALUES (:id, :p, :h, :c, :e)")
                .param("id", UUID.randomUUID()).param("p", phone).param("h", hash(phone, code))
                .param("c", java.sql.Timestamp.from(now)).param("e", java.sql.Timestamp.from(now.plus(ttl))).update();
        sender.sendVerification(phone, code, texts.domain(), texts.renderVerify(code));
        return cooldown;
    }

    /** True once, for the right code; the code is then used up. Wrong tries are counted. */
    public boolean consume(String phone, String code) {
        lock(phone);
        if (code == null || !code.matches("[0-9]{5}")) {
            return false;
        }
        Optional<Row> row = jdbc.sql("SELECT id, code_hash, failed_attempts FROM identity.phone_verification "
                + "WHERE phone = :p AND used_at IS NULL AND expires_at > now() ORDER BY created_at DESC LIMIT 1")
                .param("p", phone)
                .query((rs, n) -> new Row(rs.getObject("id", UUID.class), rs.getString("code_hash"),
                        rs.getInt("failed_attempts"))).optional();
        if (row.isEmpty() || row.get().failed() >= maxAttempts) {
            return false;
        }
        boolean right = MessageDigest.isEqual(hash(phone, code).getBytes(StandardCharsets.US_ASCII),
                row.get().hash().getBytes(StandardCharsets.US_ASCII));
        if (right) {
            jdbc.sql("UPDATE identity.phone_verification SET used_at = now() WHERE id = :id")
                    .param("id", row.get().id()).update();
        } else {
            jdbc.sql("UPDATE identity.phone_verification SET failed_attempts = failed_attempts + 1 WHERE id = :id")
                    .param("id", row.get().id()).update();
            log.debug("wrong verification code");
        }
        return right;
    }

    private record Row(UUID id, String hash, int failed) {
    }

    /** One request per phone at a time, so two quick taps cannot both pass the limits. */
    private void lock(String phone) {
        jdbc.sql("SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtext(:p))) t").param("p", "phone-verification:" + phone)
                .query(Integer.class).list();
    }

    private static String hash(String phone, String code) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((phone + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
