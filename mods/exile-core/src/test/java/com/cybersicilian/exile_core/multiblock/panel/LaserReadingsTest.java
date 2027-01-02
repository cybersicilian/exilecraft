package com.cybersicilian.exile_core.multiblock.panel;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

final class LaserReadingsTest {
    @BeforeAll static void items() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void unavailableReceiverSuppressesOnlyTheMisleadingGhost() {
        var port = new BlockPos(2, 5, -8);
        var ghost = new ItemStack(Items.REDSTONE);
        var low = MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.literal("Low")).pointing(port, ghost);
        var offline = PanelReadings.powerShortage(low, true);
        assertEquals(low.kind(), offline.kind());
        assertEquals(port, offline.at());
        assertTrue(offline.wanted().isEmpty());
        assertEquals("exile_core.machine.reading.laser_unavailable",
                assertInstanceOf(TranslatableContents.class, offline.why().getContents()).getKey());
        assertSame(low, PanelReadings.powerShortage(low, false));
        assertSame(ghost, low.wanted());
        assertEquals(1, ghost.getCount());
    }

    @Test void noTargetIsInventedAndHigherPriorityStatesStayIntact() {
        var reason = Component.literal("State");
        for (var kind : MachinePanel.Kind.values()) {
            var original = MachinePanel.State.of(kind, reason);
            assertSame(original, PanelReadings.powerShortage(original, false));
            var disconnected = PanelReadings.powerShortage(original, true);
            if (kind == MachinePanel.Kind.STARVED) {
                assertNull(disconnected.at());
                assertTrue(disconnected.wanted().isEmpty());
            } else {
                assertSame(original, disconnected);
            }
        }
    }
}
