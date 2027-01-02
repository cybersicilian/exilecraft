package com.cybersicilian.exile_core.ui.client.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class BatchReadoutTest {
    @Test void aLiveCycleCannotLookFinishedBeforeTheLastTick() {
        assertEquals(0,BatchReadout.percent(Double.NaN));
        assertEquals(0,BatchReadout.percent(-.1));
        assertEquals(30,BatchReadout.percent(.3f));
        assertEquals(99,BatchReadout.percent(.99999));
        assertEquals(1,BatchReadout.remaining(600,.99999));
        assertEquals(100,BatchReadout.percent(1));
        assertEquals(0,BatchReadout.remaining(600,1));
        assertEquals(0,BatchReadout.remaining(0,.5));
        assertEquals(450,BatchReadout.remaining(600,.25));
    }

    @Test void aSelectedOrBlockedRecipeIsNotReportedAsRunning() {
        var name=Component.literal("Ingot");
        var q=new MachinePanel.Quantity(null,Component.literal("×2"),name);
        var batch=new MachinePanel.Batch(List.of(),List.of(q),600,4);
        var waiting=Component.literal("Waiting");
        assertNull(BatchReadout.product(batch,false));
        assertNull(BatchReadout.product(null,true));
        assertNull(BatchReadout.product(new MachinePanel.Batch(List.of(q),List.of(),120,1),true));
        assertSame(waiting,BatchReadout.label(null,waiting));
        assertEquals("×2 Ingot",BatchReadout.label(BatchReadout.product(batch,true),waiting).getString());
    }

    @Test void threeRowsFitBelowTheReadoutAndClearTheFooter() {
        var bay=RackLayout.Bay.TALL;
        var entries=List.of(1,2,3,4,5,6,7,8,9);
        var rack=RackLayout.arrange(entries,i->1,0,bay,new WindowBook.Grid(3,3));
        assertEquals(1,rack.pages());
        assertEquals(9,rack.entries().size());
        int offset=30+PlateKeys.SUB_HEIGHT+BatchReadout.HEIGHT;
        assertTrue(rack.entries().getFirst().tile().y()+offset>=55+PlateKeys.SUB_HEIGHT+BatchReadout.HEIGHT);
        assertTrue(rack.entries().getLast().tile().bottom()+offset<=PlateFrame.TALL-80);
    }
}
