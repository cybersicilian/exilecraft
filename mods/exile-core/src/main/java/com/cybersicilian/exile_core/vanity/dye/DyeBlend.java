package com.cybersicilian.exile_core.vanity.dye;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * A blend's colours (0xRRGGBB), two to four, in the order the dyes lay in the grid: a gradient up the body, the first
 * colour at the feet and the last at the head.
 */
public record DyeBlend(List<Integer> colours) {
    public static final int MIN = 2, MAX = 4;

    public static final Codec<DyeBlend> CODEC = Codec.INT.listOf().comapFlatMap(DyeBlend::of, DyeBlend::colours);
    public static final StreamCodec<ByteBuf, DyeBlend> STREAM_CODEC =
            ByteBufCodecs.INT.apply(ByteBufCodecs.list(MAX)).map(DyeBlend::new, DyeBlend::colours);

    public DyeBlend {
        colours = colours.stream().map(c -> c & 0xFFFFFF).toList();
    }

    private static DataResult<DyeBlend> of(List<Integer> colours) {
        if (colours.size() < MIN || colours.size() > MAX) {
            return DataResult.error(() -> "a blend has " + MIN + " to " + MAX + " colours, not " + colours.size());
        }
        return DataResult.success(new DyeBlend(colours));
    }

    /** The colour at height {@code t}, 0 at the feet and 1 at the head, as 0xRRGGBB. */
    public int at(float t) { return ramp(colours, t); }

    /** {@code t} (0 to 1, clamped) across {@code colours} evenly, as 0xRRGGBB. */
    public static int ramp(List<Integer> colours, float t) {
        if (colours.size() == 1) return colours.get(0);
        float x = Mth.clamp(t, 0f, 1f) * (colours.size() - 1);
        int i = Math.min((int) x, colours.size() - 2);
        return lerp(x - i, colours.get(i), colours.get(i + 1));
    }

    /** {@code a} to {@code b} by {@code f}, channel by channel (0xRRGGBB). */
    public static int lerp(float f, int a, int b) {
        int r = (int) Mth.lerp(f, a >> 16 & 0xFF, b >> 16 & 0xFF);
        int g = (int) Mth.lerp(f, a >> 8 & 0xFF, b >> 8 & 0xFF);
        int bl = (int) Mth.lerp(f, a & 0xFF, b & 0xFF);
        return r << 16 | g << 8 | bl;
    }
}
