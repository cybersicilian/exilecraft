package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.forging.FoldPattern;
import com.cybersicilian.exile.rules.forging.MeltFlaws;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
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
 * @param cast     a smeltery blank ({@link CastBlank}, #301): its part was set by the cast and can't be turned
 * @param fold     the fold laid into it before the first blow ({@link Folds}, #302), if any
 * @param slag     the melt's flaws still in the piece ({@link MeltFlaws}, #304): slag pixels an impure melt left in a
 *                 cast blank. Empty for a piece laid from plain ingots, which carry no purity (Ian, 2026-12-11:
 *                 "only on the melt")
 */
public record Work(ResourceLocation part, ResourceLocation result, String material, DrawGrid.Work draw, boolean cast,
                   Optional<ResourceLocation> fold, PixelMask slag) {
    /** A piece started on the anvil: not cast, not folded. */
    public Work(ResourceLocation part, ResourceLocation result, String material, DrawGrid.Work draw) {
        this(part, result, material, draw, false, Optional.empty());
    }

    /** A piece with no flaws from its melt. */
    public Work(ResourceLocation part, ResourceLocation result, String material, DrawGrid.Work draw, boolean cast,
                Optional<ResourceLocation> fold) {
        this(part, result, material, draw, cast, fold, PixelMask.EMPTY);
    }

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
            DRAW_CODEC.fieldOf("draw").forGetter(Work::draw),
            Codec.BOOL.optionalFieldOf("cast", false).forGetter(Work::cast),
            ResourceLocation.CODEC.optionalFieldOf("fold").forGetter(Work::fold),
            Carved.MASK.optionalFieldOf("slag", PixelMask.EMPTY).forGetter(Work::slag)
    ).apply(i, Work::new));
    private static final StreamCodec<ByteBuf, Work> BARE_STREAM = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Work::part,
            ResourceLocation.STREAM_CODEC, Work::result,
            ByteBufCodecs.STRING_UTF8, Work::material,
            DRAW_STREAM, Work::draw,
            ByteBufCodecs.BOOL, Work::cast,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Work::fold,
            Work::new);
    /** {@link #BARE_STREAM} and the slag after it (a composite takes six fields at most). */
    public static final StreamCodec<ByteBuf, Work> STREAM = StreamCodec.of(
            (buf, w) -> {
                BARE_STREAM.encode(buf, w);
                Carved.MASK_STREAM.encode(buf, w.slag());
            },
            buf -> BARE_STREAM.decode(buf).withFlaws(new MeltFlaws(Carved.MASK_STREAM.decode(buf))));

    public boolean started() {
        return draw.started();
    }

    public Work with(DrawGrid.Work after) {
        return new Work(part, result, material, after, cast, fold, slag);
    }

    public Work folded(ResourceLocation with) {
        return new Work(part, result, material, draw, cast, Optional.of(with), slag);
    }

    /** The melt's flaws still in the piece (#304). */
    public MeltFlaws flaws() {
        return slag.isEmpty() ? MeltFlaws.NONE : new MeltFlaws(slag);
    }

    public Work withFlaws(MeltFlaws flaws) {
        return new Work(part, result, material, draw, cast, fold, flaws.slag());
    }

    /** The pixels' record the part carries when it comes off the anvil: holes where metal never reached, thinning. */
    public Carved marks() {
        PixelMask dark = fold.map(f -> FoldPattern.of(f.getPath()).bands(draw.piece()).and(draw.metal()))
                .orElse(PixelMask.EMPTY);
        return new Carved(draw.piece(), draw.missing(), draw.thinned().or(dark));
    }
}
