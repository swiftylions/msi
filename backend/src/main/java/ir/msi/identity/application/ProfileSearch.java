package ir.msi.identity.application;

import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.infrastructure.UserProfileRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Finds people by id (username) or by name, for choosing a collaborator. Active accounts with a profile only. */
@Service
@Transactional(readOnly = true)
public class ProfileSearch {

    public static final int LIMIT = 8;

    private final JdbcClient jdbc;
    private final UserProfileRepository profiles;

    ProfileSearch(JdbcClient jdbc, UserProfileRepository profiles) {
        this.jdbc = jdbc;
        this.profiles = profiles;
    }

    public List<UserProfile> find(String text, UUID except) {
        String q = text == null ? "" : text.strip().toLowerCase(java.util.Locale.ROOT);
        if (q.startsWith("@")) {
            q = q.substring(1);
        }
        if (q.length() < 2 || q.length() > 60) {
            return List.of();
        }
        String contains = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        List<UUID> ids = jdbc.sql("""
                SELECT p.account_id FROM identity.user_profile p
                JOIN identity.user_account a ON a.id = p.account_id
                WHERE a.status = 'ACTIVE' AND p.account_id <> ?
                  AND (lower(p.username) LIKE ? ESCAPE '\\' OR lower(p.display_name) LIKE ? ESCAPE '\\'
                       OR lower(p.stage_name) LIKE ? ESCAPE '\\')
                ORDER BY (lower(p.username) = ?) DESC, p.username LIMIT ?""")
                .params(except, contains, contains, contains, q, LIMIT).query(UUID.class).list();
        return profiles.findAllById(ids).stream()
                .sorted(java.util.Comparator.comparing(UserProfile::getUsername)).toList();
    }
}
