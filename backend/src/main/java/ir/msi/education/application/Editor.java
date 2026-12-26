package ir.msi.education.application;

import java.util.UUID;

/**
 * Who changes a course. The owner changes it while it is a draft or sent back; staff (ADMIN, OWNER) may change any
 * course in any state, also after it is published.
 */
public record Editor(UUID accountId, boolean staff) {
}
