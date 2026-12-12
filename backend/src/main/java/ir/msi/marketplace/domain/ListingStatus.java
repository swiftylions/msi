package ir.msi.marketplace.domain;

public enum ListingStatus {
    PENDING,
    /** Back with the owner to edit and send again. */
    NEEDS_CHANGES,
    PUBLISHED,
    /** Final: the owner starts over with a new course. */
    REJECTED
}
