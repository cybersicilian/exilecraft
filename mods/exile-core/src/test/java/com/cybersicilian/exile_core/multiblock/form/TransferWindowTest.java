package com.cybersicilian.exile_core.multiblock.form;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Cached endpoints share a master budget. Simulations cannot charge it or change the latch. */
final class TransferWindowTest {
    @Test void partialFillsAndSharedTickLimit() {
        var budget=new TransferWindow();
        assertEquals(8,budget.remaining(40,8,65));
        assertEquals(8,budget.remaining(40,8,65));
        budget.commit(40,3);
        assertEquals(5,budget.remaining(40,8,65));
        budget.commit(40,0);
        assertEquals(1,budget.remaining(40,4,65));
        budget.commit(40,5);
        assertEquals(0,budget.remaining(40,8,65));
        assertEquals(Integer.MAX_VALUE,budget.remaining(40,65,65));
        assertEquals(8,budget.remaining(41,8,65));
        assertEquals(0,budget.remaining(41,0,65));
        budget.commit(41,Integer.MAX_VALUE);
        budget.commit(41,1);
        assertEquals(0,budget.remaining(41,8,65));
        assertEquals(8,budget.remaining(42,8,65));
    }

    @Test void storedLatchAndThresholdRounding() {
        assertEquals(12,TransferWindow.admission(false,25,75,64,36));
        assertEquals(0,TransferWindow.admission(true,25,75,64,36));
        assertEquals(32,TransferWindow.admission(true,25,75,64,16));
        assertEquals(0,TransferWindow.admission(false,25,75,64,48));
        assertEquals(12,TransferWindow.admission(true,75,75,64,36));
        assertEquals(0,TransferWindow.room(0,64,0));
        assertEquals(0,TransferWindow.room(100,0,0));
        assertEquals(0,TransferWindow.room(100,64,-1));
        assertEquals(20,TransferWindow.room(33,63,0));
        assertEquals(1_073_741_823,TransferWindow.room(50,Integer.MAX_VALUE,0));
    }
}
