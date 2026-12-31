package com.cybersicilian.exile.rules.station;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InventoryBillTest {
    @Test void aFlexibleIngredientLeavesTheOnlyExactMatchAlone() {
        int[] counts = {1,1,12};
        var picks = Bill.pick(2, counts, (u,p) -> p == 0 || (u == 0 && p == 1));
        assertArrayEquals(new int[]{1,0}, picks);
        assertNull(Bill.assign(2, counts, (u,p) -> p < 2));
        assertArrayEquals(new int[]{1,1,12}, counts);
    }

    @Test void emptyFreeMissingAndRepeatedBills() {
        assertArrayEquals(new int[0], Bill.pick(0, new int[]{1}, (u,p) -> true));
        assertNull(Bill.pick(1, new int[0], (u,p) -> true));
        assertNull(Bill.pick(2, new int[]{1,8}, (u,p) -> p == 0));
        assertArrayEquals(new int[]{1,1,1}, Bill.pick(3, new int[]{0,3,64}, (u,p) -> p == 1));
    }
}
