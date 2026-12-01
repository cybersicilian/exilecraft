package net.vansen.fastserverpings.pipeline;

import io.netty.buffer.ByteBuf;

/** Minecraft's VarInt framing. {@link #read} throws {@link IndexOutOfBoundsException} on a partial VarInt. */
final class VarInts {
    private VarInts() {}

    static void write(ByteBuf b, int i) {
        while ((i & -128) != 0) {
            b.writeByte(i & 127 | 128);
            i >>>= 7;
        }
        b.writeByte(i);
    }

    static int read(ByteBuf b) {
        int n = 0, shift = 0;
        byte c;
        do {
            c = b.readByte();
            n |= (c & 127) << shift;
            shift += 7;
        } while ((c & 128) != 0 && shift < 35);
        return n;
    }
}
