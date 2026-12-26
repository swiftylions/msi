package ir.msi.marketplace.application;

import java.util.UUID;

/** A thing someone may report: who made it (they cannot report themselves) and how staff will recognise it. */
public record ReportTarget(UUID ownerAccountId, String label) {
}
