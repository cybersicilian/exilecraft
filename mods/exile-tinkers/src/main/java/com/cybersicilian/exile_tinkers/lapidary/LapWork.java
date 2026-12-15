package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A stone's work on the lap ({@link LapGrid.Work}), as data: saved on the wheel, and kept on a rough stone lifted off
 * part-cut as the item component {@code exile_tinkers:lap_work}, so setting it back carries on where it stopped (#683).
 */
public final class LapWork {
    private static final Codec<LapGrid.Purity> PURITY = Codec.STRING.xmap(
            id -> LapGrid.Purity.byId(id).orElse(LapGrid.Purity.CRACKED), LapGrid.Purity::id);
    private static final Codec<LapGrid.Cut> CUT = Codec.STRING.xmap(
            id -> GemCut.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, stub(id)).result()
                    .map(GemCut::cut).orElse(LapGrid.Cut.CABOCHON), GemCut::id);

    public static final Codec<LapGrid.Work> CODEC = RecordCodecBuilder.create(i -> i.group(
            PURITY.fieldOf("purity").forGetter(LapGrid.Work::purity),
            CUT.fieldOf("cut").forGetter(LapGrid.Work::cut),
            Carved.MASK.fieldOf("body").forGetter(LapGrid.Work::body),
            Carved.MASK.fieldOf("waste").forGetter(LapGrid.Work::waste),
            Carved.MASK.fieldOf("heart").forGetter(LapGrid.Work::heart),
            Carved.MASK.fieldOf("stone").forGetter(LapGrid.Work::stone)
    ).apply(i, LapGrid.Work::new));

    public static final StreamCodec<ByteBuf, LapGrid.Work> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(n -> LapGrid.Purity.values()[n], LapGrid.Purity::ordinal), LapGrid.Work::purity,
            ByteBufCodecs.VAR_INT.map(n -> LapGrid.Cut.values()[n], LapGrid.Cut::ordinal), LapGrid.Work::cut,
            Carved.MASK_STREAM, LapGrid.Work::body,
            Carved.MASK_STREAM, LapGrid.Work::waste,
            Carved.MASK_STREAM, LapGrid.Work::heart,
            Carved.MASK_STREAM, LapGrid.Work::stone,
            LapGrid.Work::new);

    private LapWork() {
    }

    /** A cut record naming only its pattern, so the one place that reads a pattern id is {@link GemCut}'s codec. */
    private static com.google.gson.JsonObject stub(String id) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("cut", id);
        o.addProperty("grade", "plain");
        return o;
    }

    /** Whether any cell has been ground off the freshly laid stone. */
    public static boolean touched(LapGrid.Work work) {
        return !work.stone().equals(LapGrid.stone());
    }
}
