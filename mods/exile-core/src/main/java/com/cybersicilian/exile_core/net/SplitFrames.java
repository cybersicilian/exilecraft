package com.cybersicilian.exile_core.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;

/** Bounds on outbound data before the length field and optional DEFLATE compression. */
public final class SplitFrames {
    private SplitFrames() {}

    public static int limit(int upstream) {
        // One MiB leaves ample room for an incompressible stream, its length and framing.
        return Math.min(upstream, 1 << 20);
    }

    public static byte[] bytes(ByteBuf encoded) {
        return ByteBufUtil.getBytes(encoded, encoded.readerIndex(), encoded.readableBytes(), false);
    }
}
