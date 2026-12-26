package ir.msi.communication.application;

import ir.msi.communication.domain.Report;
import ir.msi.communication.domain.Report.Reason;
import ir.msi.communication.domain.Report.Status;
import ir.msi.communication.domain.Report.TargetKind;
import ir.msi.communication.infrastructure.ReportRepository;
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

/** Whoever finds the target and its owner (another module) calls {@link #submit}; staff read and decide. */
@Service
@Transactional
public class ReportService {

    static final int PAGE_SIZE = 20;

    public record Item(UUID id, TargetKind kind, UUID targetId, String label, Reason reason, String note,
            Status status, Instant createdAt, Instant handledAt) {
    }

    public record Listing(long open, List<Item> items, boolean hasMore) {
    }

    private final ReportRepository reports;

    ReportService(ReportRepository reports) {
        this.reports = reports;
    }

    /** Reporting the same thing twice is quietly the same report. */
    public void submit(UUID reporter, TargetKind kind, UUID targetId, String label, Reason reason, String note) {
        if (reports.existsByReporterAccountIdAndTargetKindAndTargetId(reporter, kind, targetId)) {
            return;
        }
        reports.save(new Report(reporter, kind, targetId, label, reason, note == null ? "" : note.strip()));
    }

    @Transactional(readOnly = true)
    public Listing list(boolean open, int page) {
        Sort order = open ? Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("handledAt"), Sort.Order.desc("id"));
        PageRequest paging = PageRequest.of(page, PAGE_SIZE, order);
        Slice<Report> slice = open ? reports.findByStatus(Status.OPEN, paging)
                : reports.findByStatusNot(Status.OPEN, paging);
        List<Item> items = slice.getContent().stream()
                .map(r -> new Item(r.getId(), r.getTargetKind(), r.getTargetId(), r.getTargetLabel(), r.getReason(),
                        r.getNote(), r.getStatus(), r.getCreatedAt(), r.getHandledAt()))
                .toList();
        return new Listing(reports.countByStatus(Status.OPEN), items, slice.hasNext());
    }

    public void decide(UUID staffId, UUID reportId, Status decision) {
        if (decision == Status.OPEN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        reports.findById(reportId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
                .handle(staffId, decision);
    }
}
