package ir.msi.commerce.application;

import ir.msi.commerce.domain.PurchaseOrder;
import ir.msi.commerce.infrastructure.PurchaseOrderRepository;
import ir.msi.education.application.CourseSettlementPort;
import ir.msi.entitlement.application.PurchaseAccess;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Removing a course for good: each buyer gets the whole price back, and nobody keeps access. */
@Service
class CourseSettlement implements CourseSettlementPort {

    private final PurchaseOrderRepository orders;
    private final RefundService refunds;
    private final PurchaseAccess access;

    CourseSettlement(PurchaseOrderRepository orders, RefundService refunds, PurchaseAccess access) {
        this.orders = orders;
        this.refunds = refunds;
        this.access = access;
    }

    @Override
    public void refundBuyersAndEndAccess(UUID staffId, UUID courseId) {
        // Each refund is its own transaction; a failure stops here and the course is still whole.
        orders.findByCourseIdAndStatus(courseId, PurchaseOrder.Status.PAID)
                .forEach(order -> refunds.refund(staffId, order.getId()));
        access.removeAll(courseId);
    }
}
