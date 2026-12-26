package ir.msi.communication.infrastructure;

import ir.msi.communication.domain.Report;
import ir.msi.communication.domain.Report.Status;
import ir.msi.communication.domain.Report.TargetKind;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    boolean existsByReporterAccountIdAndTargetKindAndTargetId(UUID reporter, TargetKind kind, UUID target);

    Slice<Report> findByStatus(Status status, Pageable page);

    Slice<Report> findByStatusNot(Status status, Pageable page);

    long countByStatus(Status status);
}
