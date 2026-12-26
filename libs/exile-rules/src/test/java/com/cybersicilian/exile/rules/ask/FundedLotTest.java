package com.cybersicilian.exile.rules.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FundedLotTest {
    @Test
    void shortfallTripAndWholeCoinsAllBind() {
        assertEquals(64, FundedLot.quote(200, 64, 3, 999, 0).count());
        assertEquals(8, FundedLot.quote(8, 64, 3, 999, 0).count());
        FundedLot lot = FundedLot.quote(200, 64, 3, 53, 0);
        assertEquals(17, lot.count());
        assertEquals(51, lot.payment(17));
        assertEquals(6, lot.payment(2));
        assertThrows(IllegalArgumentException.class, () -> lot.payment(18));
        assertThrows(IllegalArgumentException.class, () -> lot.payment(-1));
        assertThrows(IllegalArgumentException.class, () -> new FundedLot(2, Long.MAX_VALUE));
    }

    @Test
    void noOverdraftNoOverflowNoPayForMissingGoods() {
        for (long price : new long[]{1, 3, 10, Long.MAX_VALUE / 2, Long.MAX_VALUE}) {
            for (long treasury : new long[]{0, 1, 17, Long.MAX_VALUE}) {
                for (long purse : new long[]{0, 10, Long.MAX_VALUE - 1, Long.MAX_VALUE}) {
                    FundedLot lot = FundedLot.quote(200, 64, price, treasury, purse);
                    for (int took = 0; took <= lot.count(); took++) {
                        long paid = lot.payment(took);
                        assertEquals(Math.multiplyExact(took, price), paid);
                        assertTrue(paid <= treasury);
                        assertTrue(Math.addExact(purse, paid) >= purse);
                    }
                }
            }
        }
        assertEquals(0, FundedLot.quote(1, 64, 3, 2, 0).count());
        assertEquals(0, FundedLot.quote(0, 64, 1, 100, 0).count());
    }
}
