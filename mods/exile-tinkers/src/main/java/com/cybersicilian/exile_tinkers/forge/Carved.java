package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a whittled or carved part's pixels went through, so the item shows it pixel for pixel ({@code CarveGrid}):
 * the {@code piece} it was cut to (its sprite's shape), the pixels of it that were cut or torn away ({@code missing},
 * drawn as holes) and the ones beside a tear ({@code rough}, drawn splintered). On a part as {@link Forge#CARVED};
 * a tool keeps each part's by part index in {@link Forge#PART_MARKS}.
 */
public record Carved(PixelMask piece, PixelMask missing, PixelMask rough) {
    public static final Codec<PixelMask> MASK = Codec.LONG.listOf(4, 4).xmap(PixelMask::of, PixelMask::words);
    public static final StreamCodec<ByteBuf, PixelMask> MASK_STREAM =
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(4)).map(PixelMask::of, PixelMask::words);

    public static final Codec<Carved> CODEC = RecordCodecBuilder.create(i -> i.group(
            MASK.fieldOf("piece").forGetter(Carved::piece),
            MASK.fieldOf("missing").forGetter(Carved::missing),
            MASK.fieldOf("rough").forGetter(Carved::rough)
    ).apply(i, Carved::new));

    public static final StreamCodec<ByteBuf, Carved> STREAM = StreamCodec.composite(
            MASK_STREAM, Carved::piece,
            MASK_STREAM, Carved::missing,
            MASK_STREAM, Carved::rough,
            Carved::new);

    /** A tool's parts' marks, by part index (only the parts that were carved). */
    public record Parts(Map<Integer, Carved> byIndex) {
        public static final Codec<Parts> CODEC = Codec.unboundedMap(Codec.STRING.xmap(Integer::parseInt,
                String::valueOf), Carved.CODEC).xmap(Parts::new, Parts::byIndex);
        public static final StreamCodec<ByteBuf, Parts> STREAM = ByteBufCodecs.map(java.util.HashMap::new,
                ByteBufCodecs.VAR_INT, Carved.STREAM).map(Parts::new, p -> new java.util.HashMap<>(p.byIndex()));

        public Parts {
            byIndex = Map.copyOf(byIndex);
        }
    }

    /** Whether there is anything to show (a clean piece looks as Tinkers draws it). */
    public boolean marked() {
        return !missing.isEmpty() || !rough.isEmpty();
    }
}
