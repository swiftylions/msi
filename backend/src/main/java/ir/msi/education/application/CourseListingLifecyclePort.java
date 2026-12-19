package ir.msi.education.application;

import java.util.UUID;

/** Education-facing contract for publication state, which the marketplace module owns. */
public interface CourseListingLifecyclePort {

    /** Whether the course has ever been published. Such a course is never physically deleted. */
    boolean wasPublished(UUID courseId);

    void sendBackForChanges(UUID courseId, UUID reviewerId, String note);

    void permanentlyDelete(UUID courseId);
}
