package ir.msi.marketplace.domain;

/**
 * The owner's price formula (docs/adr/0001): the site-wide adjustment is applied to the publisher's base price, and
 * the commission is added on top. Fractions below one Rial are dropped.
 */
public record Quote(long basePriceRial, int adjustmentBps, int commissionBps, long sellerShareRial,
        long platformShareRial, long finalPriceRial) {

    public static final long MAX_BASE_RIAL = 1_000_000_000_000L;
    private static final long WHOLE = 10_000;

    public static Quote of(long basePriceRial, int adjustmentBps, int commissionBps) {
        long seller = Math.multiplyExact(basePriceRial, WHOLE + adjustmentBps) / WHOLE;
        long total = Math.multiplyExact(seller, WHOLE + commissionBps) / WHOLE;
        return new Quote(basePriceRial, adjustmentBps, commissionBps, seller, total - seller, total);
    }
}
