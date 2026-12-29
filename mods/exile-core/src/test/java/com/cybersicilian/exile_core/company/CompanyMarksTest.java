package com.cybersicilian.exile_core.company;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class CompanyMarksTest {
    @Test void aFlareBurstCannotOverflowTheWireOrPushOutTheParty() {
        var all = new ArrayList<CompanyNet.Mark>();
        for (int i = 0; i < 31; i++) all.add(new CompanyNet.Mark("Ally " + i, i, -i, 1));
        for (int i = 0; i < 200; i++) all.add(new CompanyNet.Mark(CompanyNet.Mark.FLARE + "Fire", i, i, -1));
        for (int count : new int[]{31, 63, 64, 65, all.size()}) {
            var message = new CompanyNet.Marks(all.subList(0, count));
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                CompanyNet.Marks.CODEC.encode(buf, message);
                var received = CompanyNet.Marks.CODEC.decode(buf);
                assertEquals(all.subList(0, Math.min(count, 64)), received.marks());
                assertEquals(count > 31, received.marks().getLast().flare());
                assertFalse(buf.isReadable());
            } finally {
                buf.release();
            }
        }
        for (int count : new int[]{-1, 65, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeVarInt(count);
                assertThrows(io.netty.handler.codec.DecoderException.class, () -> CompanyNet.Marks.CODEC.decode(buf));
                assertFalse(buf.isReadable());
            } finally {
                buf.release();
            }
        }
    }
}
