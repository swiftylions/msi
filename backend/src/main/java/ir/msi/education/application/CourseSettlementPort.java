package ir.msi.education.application;

import java.util.UUID;

/** Education-facing contract for money and access, which commerce and entitlement own. */
public interface CourseSettlementPort {

    /**
     * Pays every buyer of the course back (taken from the seller's earnings) and ends every access to it, however it
     * was given. Throws if any buyer could not be paid back, so nothing is removed after a half-done refund.
     */
    void refundBuyersAndEndAccess(UUID staffId, UUID courseId);
}
