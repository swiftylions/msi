package ir.msi.marketplace.application;

import java.util.List;
import java.util.UUID;

/** Which courses an account has access to. The entitlement module, which owns that, implements it. */
public interface PurchasedCoursesPort {

    /** Newest first. */
    List<UUID> courseIdsOf(UUID accountId);
}
