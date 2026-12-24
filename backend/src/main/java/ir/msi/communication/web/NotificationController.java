package ir.msi.communication.web;

import ir.msi.communication.application.NotificationService;
import ir.msi.communication.application.NotificationService.Listing;
import ir.msi.identity.AccountPrincipal;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Signed-in only (the default); every call is about the caller's own notifications. */
@RestController
class NotificationController {

    private final NotificationService notifications;

    NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/api/notifications")
    Listing list(@AuthenticationPrincipal AccountPrincipal me, @RequestParam(defaultValue = "0") int page) {
        if (page < 0 || page > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return notifications.list(me.accountId(), page);
    }

    @GetMapping("/api/notifications/unread-count")
    Map<String, Long> unread(@AuthenticationPrincipal AccountPrincipal me) {
        return Map.of("unread", notifications.unread(me.accountId()));
    }

    @PutMapping("/api/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void readAll(@AuthenticationPrincipal AccountPrincipal me) {
        notifications.markAllRead(me.accountId());
    }

    @PutMapping("/api/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        notifications.markRead(me.accountId(), id);
    }
}
