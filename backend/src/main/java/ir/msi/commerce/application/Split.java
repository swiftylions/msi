package ir.msi.commerce.application;

import ir.msi.marketplace.application.CollaboratorService;
import ir.msi.marketplace.application.CollaboratorService.Share;
import ir.msi.paymentfinance.application.PaymentService.Payee;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Shares the seller's part of a sale. Each collaborator gets their part rounded down; the owner gets all the rest. */
final class Split {

    private Split() {
    }

    /** The owner is first; the amounts always add up to {@code sellerShareRial} exactly. */
    static List<Payee> payees(UUID owner, long sellerShareRial, List<Share> collaborators) {
        List<Payee> others = new ArrayList<>();
        long given = 0;
        for (Share share : collaborators) {
            long amount = Math.multiplyExact(sellerShareRial, (long) share.shareBp()) / CollaboratorService.WHOLE;
            if (amount > 0) {
                others.add(new Payee(share.accountId(), amount));
                given += amount;
            }
        }
        List<Payee> all = new ArrayList<>();
        all.add(new Payee(owner, sellerShareRial - given));
        all.addAll(others);
        return all;
    }
}
