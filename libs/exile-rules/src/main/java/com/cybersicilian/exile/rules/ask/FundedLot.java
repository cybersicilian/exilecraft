package com.cybersicilian.exile.rules.ask;

/** One cash-backed offer. Price the same unit for both the full lot and any smaller accepted delivery. */
public record FundedLot(int count, long each) {
    public FundedLot {
        if (count < 0 || each <= 0 || count > Long.MAX_VALUE / each) {
            throw new IllegalArgumentException("Invalid lot or unit price");
        }
    }

    /** Cap before multiplying, including the receiver's purse headroom. Zero means no offer. */
    public static FundedLot quote(int shortfall, int limit, long price, long budget, long balance) {
        if (price <= 0 || balance < 0 || budget <= 0) return new FundedLot(0, 1);
        long funds = Math.min(budget, Long.MAX_VALUE - balance);
        int requested = Math.max(0, Math.min(shortfall, limit));
        return new FundedLot((int) Math.min(requested, funds / price), price);
    }

    public long payment(int delivered) {
        if (delivered < 0 || delivered > count) throw new IllegalArgumentException("Outside the offer");
        return delivered * each;
    }
}
