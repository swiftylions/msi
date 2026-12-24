package ir.msi.communication.application;

import ir.msi.communication.domain.Notification;
import ir.msi.communication.domain.Notification.Kind;
import ir.msi.communication.infrastructure.NotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Other modules call {@link #notify}; a person reads and clears only their own. */
@Service
@Transactional
public class NotificationService {

    static final int PAGE_SIZE = 20;

    public record Item(UUID id, Kind kind, UUID courseId, String courseTitle, String note, Instant createdAt,
            boolean read) {
    }

    public record Listing(long unread, List<Item> items, boolean hasMore) {
    }

    private final NotificationRepository notifications;

    NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** Joins the caller's transaction, so a notification never outlives a sale that rolled back. */
    public void notify(UUID accountId, Kind kind, UUID courseId, String courseTitle, String note) {
        notifications.save(new Notification(accountId, kind, courseId, courseTitle, note));
    }

    @Transactional(readOnly = true)
    public Listing list(UUID accountId, int page) {
        Slice<Notification> slice = notifications.findByAccountId(accountId, PageRequest.of(page, PAGE_SIZE,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        List<Item> items = slice.getContent().stream()
                .map(n -> new Item(n.getId(), n.getKind(), n.getCourseId(), n.getCourseTitle(), n.getNote(),
                        n.getCreatedAt(), n.getReadAt() != null))
                .toList();
        return new Listing(unread(accountId), items, slice.hasNext());
    }

    @Transactional(readOnly = true)
    public long unread(UUID accountId) {
        return notifications.countByAccountIdAndReadAtIsNull(accountId);
    }

    public void markAllRead(UUID accountId) {
        notifications.markAllRead(accountId, Instant.now());
    }

    public void markRead(UUID accountId, UUID id) {
        notifications.findByIdAndAccountId(id, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
                .markRead();
    }
}
