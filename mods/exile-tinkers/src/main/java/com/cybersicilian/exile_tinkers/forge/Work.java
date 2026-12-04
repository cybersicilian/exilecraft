package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Item component {@code exile_tinkers:work}: a piece part-way through the anvil ({@link DrawGrid}). It rides on the
 * ingots themselves, so the smith can lift a piece that has gone cold, reheat it and put it back without losing the
 * work, and it goes to the client whole, so the anvil draws the part as far as it has been drawn out.
 *
 * @param part     the part row being made ({@code exile/forging/parts})
 * @param result   the part item it makes
 * @param material the Tinkers material it is made in
 * @param draw     the metal on the anvil, pixel by pixel
 */
public record Work(ResourceLocation part, ResourceLocation result, String material, DrawGrid.Work draw) {
    public static final Codec<DrawGrid.Work> DRAW_CODEC = RecordCodecBuilder.create(i -> i.group(
            Carved.MASK.fieldOf("piece").forGetter(DrawGrid.Work::piece),
            Codec.INT.fieldOf("root").forGetter(DrawGrid.Work::root),
            Carved.MASK.fieldOf("metal").forGetter(DrawGrid.Work::metal),
            Carved.MASK.fieldOf("thin").forGetter(DrawGrid.Work::thin),
            Carved.MASK.fieldOf("burrs").forGetter(DrawGrid.Work::burrs),
            Carved.MASK.fieldOf("cracked").forGetter(DrawGrid.Work::cracked),
            Codec.INT.fieldOf("reserve").forGetter(DrawGrid.Work::reserve),
            Codec.INT.fieldOf("blows").forGetter(DrawGrid.Work::blows),
            Codec.INT.fieldOf("min_blows").forGetter(DrawGrid.Work::minBlows)
    ).apply(i, DrawGrid.Work::new));

    public static final StreamCodec<ByteBuf, DrawGrid.Work> DRAW_STREAM = StreamCodec.of(
            (buf, w) -> {
                for (PixelMask m : new PixelMask[]{w.piece(), w.metal(), w.thin(), w.burrs(), w.cracked()}) {
                    Carved.MASK_STREAM.encode(buf, m);
                }
                for (int n : new int[]{w.root(), w.reserve(), w.blows(), w.minBlows()}) {
                    ByteBufCodecs.VAR_INT.encode(buf, n);
                }
            },
            buf -> {
                PixelMask[] m = new PixelMask[5];
                for (int k = 0; k < m.length; k++) {
                    m[k] = Carved.MASK_STREAM.decode(buf);
                }
                int[] n = new int[4];
                for (int k = 0; k < n.length; k++) {
                    n[k] = ByteBufCodecs.VAR_INT.decode(buf);
                }
                return new DrawGrid.Work(m[0], n[0], m[1], m[2], m[3], m[4], n[1], n[2], n[3]);
            });

    public static final Codec<Work> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("part").forGetter(Work::part),
            ResourceLocation.CODEC.fieldOf("result").forGetter(Work::result),
            Codec.STRING.fieldOf("material").forGetter(Work::material),
            DRAW_CODEC.fieldOf("draw").forGetter(Work::draw)
    ).apply(i, Work::new));
    public static final StreamCodec<ByteBuf, Work> STREAM = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Work::part,
            ResourceLocation.STREAM_CODEC, Work::result,
            ByteBufCodecs.STRING_UTF8, Work::material,
            DRAW_STREAM, Work::draw,
            Work::new);

    public boolean started() {
        return draw.started();
    }

    public Work with(DrawGrid.Work after) {
        return new Work(part, result, material, after);
    }

    /** The pixels' record the part carries when it comes off the anvil: holes where metal never reached, thinning. */
    public Carved marks() {
        return new Carved(draw.piece(), draw.missing(), draw.thinned());
    }
}
