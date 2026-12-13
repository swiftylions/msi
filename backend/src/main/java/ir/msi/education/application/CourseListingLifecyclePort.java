package ir.msi.education.application;

import java.util.UUID;

/** Education-facing contract for lifecycle changes owned by the marketplace module. */
public interface CourseListingLifecyclePort {

    void restoreForChanges(UUID courseId, UUID reviewerId, String ownerMessage);

    void restoreRejected(UUID courseId, UUID reviewerId, String ownerMessage);

    void permanentlyDelete(UUID courseId);
}
