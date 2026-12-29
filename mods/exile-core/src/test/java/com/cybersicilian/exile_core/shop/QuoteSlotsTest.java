package com.cybersicilian.exile_core.shop;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.shop.CounterTrade.Quotes;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class QuoteSlotsTest {
    @Test void sparseQuotesRestoreClearedPricesAndChangesOfKind() {
        var last = new Quotes(12, new long[45], new byte[45]);
        last.copper()[44] = 59;
        last.kind()[1] = CounterTrade.MARKET;
        last.copper()[1] = 60;
        var next = new Quotes(12, last.copper().clone(), last.kind().clone());
        next.kind()[1] = CounterTrade.BUYS;
        next.copper()[44] = 0;
        assertEquals(0, next.since(next).changed());
        assertEquals(Quotes.ALL, next.since(null).changed());
        var delta = next.since(last);
        assertEquals(2L | (1L << 44), delta.changed());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Quotes.CODEC.encode(buf, delta);
            assertTrue(buf.readableBytes() < 20);
            var received = Quotes.CODEC.decode(buf);
            assertFalse(buf.isReadable());
            var combined = received.applyTo(last);
            assertArrayEquals(next.kind(), combined.kind());
            assertArrayEquals(next.copper(), combined.copper());
            assertEquals(59, last.copper()[44]);
            var other = new Quotes(13, new long[45], new byte[45]);
            assertSame(other, received.applyTo(other));
            assertEquals(Quotes.ALL, next.since(other).changed());
            buf.clear().writeByte(12).writeLong(-1);
            assertThrows(IllegalArgumentException.class, () -> Quotes.CODEC.decode(buf));
        } finally {
            buf.release();
        }
    }
}
