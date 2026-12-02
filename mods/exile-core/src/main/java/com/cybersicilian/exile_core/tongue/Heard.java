package com.cybersicilian.exile_core.tongue;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How a line reaches one listener: the tongue it is in ("" for the common one), the share of that tongue's words they
 * know, how far past that they guess, and whether they can put a name to the tongue.
 */
public record Heard(String tongue, float known, float guess, boolean named) {
    public static final Heard PLAIN = new Heard("", 1, 0, false);

    public static final StreamCodec<ByteBuf, Heard> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Heard::tongue, ByteBufCodecs.FLOAT, Heard::known,
            ByteBufCodecs.FLOAT, Heard::guess, ByteBufCodecs.BOOL, Heard::named, Heard::new);

    public boolean plain() { return tongue.isEmpty() || known >= 1; }
}
