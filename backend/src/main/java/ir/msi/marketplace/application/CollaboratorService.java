package ir.msi.marketplace.application;

import ir.msi.communication.application.NotificationService;
import ir.msi.communication.domain.Notification.Kind;
import ir.msi.education.application.CourseService;
import ir.msi.education.domain.Course;
import ir.msi.identity.application.ProfileSearch;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.domain.Username;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Up to four people besides the owner share what a course earns. The owner chooses them and their parts while the
 * course is still a draft or sent back; each person accepts their own part; once the course is sent for review the
 * split is locked. The owner keeps whatever is not given away.
 */
@Service
@Transactional
public class CollaboratorService {

    public static final int MAX = 4;
    public static final int WHOLE = 10_000;

    public enum Status { PENDING, ACCEPTED }

    public record Input(String username, int shareBp) {
    }

    public record Member(UUID accountId, String username, String displayName, int shareBp, Status status) {
    }

    /** @param ownerShareBp what the owner keeps; {@code editable} is false once the course is sent for review */
    public record Overview(int ownerShareBp, List<Member> members, boolean editable) {
    }

    public record Credit(String username, String displayName) {
    }

    public record Invitation(UUID courseId, String courseTitle, String ownerName, int shareBp, Status status,
            boolean locked) {
    }

    public record Share(UUID accountId, int shareBp) {
    }

    private final JdbcClient jdbc;
    private final CourseService courses;
    private final ProfileService profiles;
    private final ProfileSearch search;
    private final NotificationService notifications;

    CollaboratorService(JdbcClient jdbc, CourseService courses, ProfileService profiles, ProfileSearch search,
            NotificationService notifications) {
        this.jdbc = jdbc;
        this.courses = courses;
        this.profiles = profiles;
        this.search = search;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<UserProfile> find(UUID me, String text) {
        return search.find(text, me);
    }

    @Transactional(readOnly = true)
    public Overview overview(UUID ownerId, UUID courseId) {
        Course course = courses.owned(ownerId, courseId);
        List<Member> members = members(courseId);
        return new Overview(WHOLE - members.stream().mapToInt(Member::shareBp).sum(), members, course.isEditable());
    }

    /** Replaces the whole list. Someone whose part is unchanged keeps their answer; anything else asks again. */
    public void replace(UUID ownerId, UUID courseId, List<Input> wanted) {
        Course course = courses.owned(ownerId, courseId);
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "the split is locked");
        }
        if (wanted.size() > MAX) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "at most " + MAX + " collaborators");
        }
        Map<UUID, Integer> chosen = new HashMap<>();
        int total = 0;
        for (Input input : wanted) {
            if (input == null || input.username() == null || input.shareBp() < 1 || input.shareBp() >= WHOLE) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "a part must be between 0 and 100 percent");
            }
            UserProfile person = Username.normalize(input.username()).flatMap(profiles::byUsername).orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "unknown person"));
            if (person.getAccountId().equals(ownerId)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "the owner is not a collaborator");
            }
            if (chosen.put(person.getAccountId(), input.shareBp()) != null) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "the same person twice");
            }
            total += input.shareBp();
        }
        if (total >= WHOLE) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "the owner must keep a part");
        }
        Map<UUID, Member> existing = members(courseId).stream().collect(Collectors.toMap(Member::accountId, Function.identity()));
        for (UUID gone : new HashSet<>(existing.keySet())) {
            if (!chosen.containsKey(gone)) {
                jdbc.sql("DELETE FROM marketplace.course_collaborator WHERE course_id = ? AND account_id = ?")
                        .params(courseId, gone).update();
            }
        }
        String ownerName = profiles.byAccountIds(List.of(ownerId)).stream().findFirst()
                .map(UserProfile::getDisplayName).orElse(null);
        for (var entry : chosen.entrySet()) {
            Member before = existing.get(entry.getKey());
            if (before != null && before.shareBp() == entry.getValue()) {
                continue;
            }
            jdbc.sql("""
                    INSERT INTO marketplace.course_collaborator (course_id, account_id, share_bp, status)
                    VALUES (?, ?, ?, 'PENDING')
                    ON CONFLICT (course_id, account_id) DO UPDATE SET share_bp = EXCLUDED.share_bp, status = 'PENDING'""")
                    .params(courseId, entry.getKey(), entry.getValue()).update();
            notifications.notify(entry.getKey(), Kind.COLLAB_INVITE, courseId, course.details().title(), ownerName);
        }
    }

    /** Everything this person was asked to join or has joined. */
    @Transactional(readOnly = true)
    public List<Invitation> invitations(UUID accountId) {
        return jdbc.sql("SELECT course_id, share_bp, status FROM marketplace.course_collaborator "
                + "WHERE account_id = ? ORDER BY created_at DESC LIMIT 100").param(accountId)
                .query((rs, n) -> new Object[] {rs.getObject(1, UUID.class), rs.getInt(2), rs.getString(3)}).list()
                .stream().flatMap(row -> courses.find((UUID) row[0]).stream().map(course -> new Invitation(
                        course.getId(), course.details().title(), nameOf(course.getOwnerAccountId()), (Integer) row[1],
                        Status.valueOf((String) row[2]), !course.isEditable()))).toList();
    }

    /** Accepting or declining (or leaving) is possible only while the split is not locked. */
    public void answer(UUID accountId, UUID courseId, boolean accept) {
        Course course = courses.find(courseId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean mine = jdbc.sql("SELECT count(*) FROM marketplace.course_collaborator WHERE course_id = ? AND account_id = ?")
                .params(courseId, accountId).query(Long.class).single() > 0;
        if (!mine) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "the split is locked");
        }
        if (accept) {
            jdbc.sql("UPDATE marketplace.course_collaborator SET status = 'ACCEPTED' WHERE course_id = ? AND account_id = ?")
                    .params(courseId, accountId).update();
        } else {
            jdbc.sql("DELETE FROM marketplace.course_collaborator WHERE course_id = ? AND account_id = ?")
                    .params(courseId, accountId).update();
        }
    }

    @Transactional(readOnly = true)
    public long pending(UUID courseId) {
        return jdbc.sql("SELECT count(*) FROM marketplace.course_collaborator WHERE course_id = ? AND status = 'PENDING'")
                .param(courseId).query(Long.class).single();
    }

    /** The parts of those who accepted; the owner's is what remains. */
    @Transactional(readOnly = true)
    public List<Share> shares(UUID courseId) {
        return jdbc.sql("SELECT account_id, share_bp FROM marketplace.course_collaborator "
                + "WHERE course_id = ? AND status = 'ACCEPTED' ORDER BY account_id").param(courseId)
                .query((rs, n) -> new Share(rs.getObject(1, UUID.class), rs.getInt(2))).list();
    }

    /** Names shown beside a published course. */
    @Transactional(readOnly = true)
    public List<Credit> credits(UUID courseId) {
        List<UUID> ids = shares(courseId).stream().map(Share::accountId).toList();
        return profiles.byAccountIds(ids).stream()
                .sorted(java.util.Comparator.comparing(UserProfile::getUsername))
                .map(p -> new Credit(p.getUsername(), p.getDisplayName())).toList();
    }

    @Transactional(readOnly = true)
    public Set<UUID> courseIdsOf(UUID accountId) {
        return new HashSet<>(jdbc.sql("SELECT course_id FROM marketplace.course_collaborator "
                + "WHERE account_id = ? AND status = 'ACCEPTED'").param(accountId).query(UUID.class).list());
    }

    private List<Member> members(UUID courseId) {
        record Row(UUID accountId, int shareBp, Status status) {
        }
        List<Row> rows = jdbc.sql("SELECT account_id, share_bp, status FROM marketplace.course_collaborator "
                + "WHERE course_id = ? ORDER BY created_at, account_id").param(courseId)
                .query((rs, n) -> new Row(rs.getObject(1, UUID.class), rs.getInt(2), Status.valueOf(rs.getString(3)))).list();
        Map<UUID, UserProfile> named = profiles.byAccountIds(rows.stream().map(Row::accountId).toList()).stream()
                .collect(Collectors.toMap(UserProfile::getAccountId, Function.identity()));
        return rows.stream().map(r -> {
            UserProfile p = named.get(r.accountId());
            return new Member(r.accountId(), p == null ? "" : p.getUsername(), p == null ? "" : p.getDisplayName(),
                    r.shareBp(), r.status());
        }).toList();
    }

    private String nameOf(UUID accountId) {
        return profiles.byAccountIds(List.of(accountId)).stream().findFirst().map(UserProfile::getDisplayName).orElse("");
    }
}
