package ir.msi.marketplace.application;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Who studies a course. The entitlement module, which owns that, implements it. */
public interface CourseStudentsPort {

    /** Accounts that bought each course and still have access; courses nobody bought are absent. */
    Map<UUID, Long> studentCounts(Collection<UUID> courseIds);

    /** Whether the account currently has access to the course (bought or granted). */
    boolean hasAccess(UUID accountId, UUID courseId);
}
