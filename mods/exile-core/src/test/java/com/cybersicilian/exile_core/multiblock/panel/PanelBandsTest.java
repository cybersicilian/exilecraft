package com.cybersicilian.exile_core.multiblock.panel;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Random;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

class PanelBandsTest {
    private static PanelBands full() {
        var fields = new byte[PanelBands.COUNT][];
        for (int i = 0; i < fields.length; i++) fields[i] = new byte[]{(byte)i};
        return new PanelBands(fields);
    }

    @Test void independentCrewAndCompleteReopen() {
        var machine = full();
        var a = machine.withCrew(new byte[]{1, 2});
        var b = machine.withCrew(new byte[]{0});
        assertEquals(1 << PanelBands.CREW, b.since(a).mask());
        assertEquals(0, full().since(machine).mask());
        assertEquals(PanelBands.ALL, b.since(null).mask());
        assertArrayEquals(new byte[]{1, 2}, a.fields()[PanelBands.CREW]);
        assertSame(b, b.applyTo(a));
        assertThrows(IllegalArgumentException.class, () -> b.since(a).applyTo(null));
    }

    @Test void sparseWireRoundTripsEveryField() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var rng = new Random(3798);
            PanelBands last = null;
            for (int n = 0; n < 200; n++) {
                var next = full();
                for (byte[] field : next.fields()) if (rng.nextBoolean()) rng.nextBytes(field);
                var packet = new MachinePanels.Show(next.since(last), last == null);
                MachinePanels.Show.CODEC.encode(buf, packet);
                var copy = MachinePanels.Show.CODEC.decode(buf);
                assertFalse(buf.isReadable());
                assertEquals(last == null, copy.opens());
                last = copy.bands().applyTo(last);
                assertTrue(Arrays.deepEquals(next.fields(), last.fields()));
                buf.clear();
            }
            buf.writeBoolean(true);
            buf.writeVarInt(1);
            assertThrows(IllegalArgumentException.class, () -> MachinePanels.Show.CODEC.decode(buf));
        } finally {
            buf.release();
        }
    }
}
