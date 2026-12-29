package com.cybersicilian.exile_core.cue.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.cue.Tells;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TellRendererTest {
    @AfterEach void reset() { TellRenderer.clear(); }

    private static Tells.Show at(BlockPos pos, boolean on) {
        return new Tells.Show(pos, on, false, 0, 0, List.of(), (byte) -1, (byte) -1, List.of(), "wait", List.of());
    }

    @Test void refreshCannotReviveAFoldOrCrossSessions() {
        BlockPos here = BlockPos.ZERO;
        var pulse = new Tells.Refresh(here);
        TellRenderer.show(at(here, true));
        TellRenderer.refresh(pulse);
        assertEquals("wait", TellRenderer.step(here));
        TellRenderer.show(at(here, false));
        TellRenderer.refresh(pulse);
        assertNull(TellRenderer.step(here));
        TellRenderer.show(at(here.above(), true));
        TellRenderer.refresh(pulse);
        assertEquals("wait", TellRenderer.step(here.above()));
        TellRenderer.clear();
        TellRenderer.refresh(new Tells.Refresh(here.above()));
        assertNull(TellRenderer.step(here.above()));
    }
}
