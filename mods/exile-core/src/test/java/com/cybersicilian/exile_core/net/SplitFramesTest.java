package com.cybersicilian.exile_core.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.EncoderException;
import java.util.Random;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.CompressionEncoder;
import net.minecraft.network.VarInt;
import net.minecraft.network.Varint21LengthFieldPrepender;
import net.neoforged.neoforge.network.filters.GenericPacketSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SplitFramesTest {
    @Test
    void nightlyFrameExceedsTheThreeBytePrefix() {
        assertEquals(3, VarInt.getByteSize(2_097_151));
        assertEquals(4, VarInt.getByteSize(2_097_152));
        var wire = new EmbeddedChannel(new Varint21LengthFieldPrepender());
        try {
            assertThrows(EncoderException.class, () -> wire.writeOutbound(Unpooled.buffer(2_272_320).writeZero(2_272_320)));
        } finally {
            wire.finishAndReleaseAll();
        }
    }

    @Test
    void fullEnvelopeFitsEvenWhenDeflateExpandsIt() {
        for (boolean compressed : new boolean[]{false, true}) {
            int upstream = compressed ? CompressionDecoder.MAXIMUM_UNCOMPRESSED_LENGTH
                    : CompressionDecoder.MAXIMUM_COMPRESSED_LENGTH;
            int limit = SplitFrames.limit(upstream);
            int part = GenericPacketSplitter.determineMaxPayloadSize(limit);
            assertTrue(part > 0 && part < limit);
            byte[] envelope = new byte[limit];
            new Random(3708).nextBytes(envelope);
            var wire = new EmbeddedChannel(new Varint21LengthFieldPrepender());
            if (compressed) wire.pipeline().addLast(new CompressionEncoder(256));
            try {
                assertTrue(wire.writeOutbound(Unpooled.wrappedBuffer(envelope)));
                ByteBuf frame = wire.readOutbound();
                try {
                    int size = VarInt.read(frame);
                    assertEquals(size, frame.readableBytes());
                    assertTrue(size < (1 << 21));
                    if (compressed) assertTrue(size > limit);
                } finally {
                    frame.release();
                }
            } finally {
                wire.finishAndReleaseAll();
            }
        }
    }

    @Test
    void splitInputExcludesConsumedPrefixAndSpareCapacity() {
        byte[] packet = new byte[2_272_320];
        new Random(3708).nextBytes(packet);
        ByteBuf buf = Unpooled.buffer(4 << 20);
        try {
            buf.writeByte(99).writeBytes(packet).skipBytes(1);
            assertArrayEquals(packet, SplitFrames.bytes(buf));
            assertEquals(1, buf.readerIndex());
        } finally {
            buf.release();
        }
    }
}
