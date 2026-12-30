package com.cybersicilian.exile.rules.command;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MaterialBillTest {
    @Test void consumeSparePartsOnceAndRoundTheLastBatchUp() {
        assertEquals(0, MaterialBill.logs(-1, -2, 4));
        assertEquals(2, MaterialBill.logs(-1, -2, 5));
        assertEquals(6, MaterialBill.stone(-6, 5));
        assertEquals(0, MaterialBill.stone(-6, 4));
        assertEquals(25, MaterialBill.logs(4, 41, 28));
        assertEquals(19, MaterialBill.logs(4, 17, 28));
        assertEquals(12, MaterialBill.logs(0, 15, 20));
        assertEquals(66, MaterialBill.logs(8, 88, 96));
        assertEquals(227, MaterialBill.logs(186, 161, 0));
        assertEquals("dark_oak", MaterialBill.species("dark_oak_stone"));
        assertEquals("dark_oak", MaterialBill.species("dark_oak"));
    }
}
