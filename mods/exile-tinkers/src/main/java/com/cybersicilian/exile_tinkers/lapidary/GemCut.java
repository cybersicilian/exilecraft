package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Item component {@code exile_tinkers:cut} on an Apotheosis gem cut on the lapidary wheel (#683,
 * docs/gemcutting-and-jewelry.md): the pattern it was cut to, its cut grade, the cells of the gem ground away (shown
 * on the gem the way a carved part shows its tears) and who cut it. A gem without it is a rough stone: it can't be set
 * in a socket ({@code bridge/GemSetting}) and draws as rough.
 */
public record GemCut(LapGrid.Cut cut, ForgeQuality grade, PixelMask lost, String cutter) {
    private static final Codec<LapGrid.Cut> PATTERN = Codec.STRING.xmap(GemCut::pattern, GemCut::id);
    public static final Codec<GemCut> CODEC = RecordCodecBuilder.create(i -> i.group(
            PATTERN.fieldOf("cut").forGetter(GemCut::cut),
            Forged.QUALITY.fieldOf("grade").forGetter(GemCut::grade),
            Carved.MASK.optionalFieldOf("lost", PixelMask.EMPTY).forGetter(GemCut::lost),
            Codec.STRING.optionalFieldOf("cutter", "").forGetter(GemCut::cutter)
    ).apply(i, GemCut::new));
    public static final StreamCodec<ByteBuf, GemCut> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(n -> LapGrid.Cut.values()[n], LapGrid.Cut::ordinal), GemCut::cut,
            Forged.QUALITY_STREAM, GemCut::grade,
            Carved.MASK_STREAM, GemCut::lost,
            ByteBufCodecs.STRING_UTF8, GemCut::cutter,
            GemCut::new);

    /** A pattern's id, as saved and as its lang key ends. */
    public static String id(LapGrid.Cut cut) {
        return cut.name().toLowerCase(Locale.ROOT);
    }

    private static LapGrid.Cut pattern(String id) {
        for (LapGrid.Cut c : LapGrid.Cut.values()) {
            if (id(c).equals(id)) {
                return c;
            }
        }
        return LapGrid.Cut.CABOCHON;
    }

    /** Whether {@code gem} has been cut. */
    public static boolean is(ItemStack gem) {
        return gem.has(Lapidary.CUT.get());
    }

    /** {@code gem} marked as a clean cut of its purity's pattern by nobody's hand: for tests, and gear that comes set. */
    public static ItemStack stamp(ItemStack gem) {
        LapGrid.Purity purity = Lapidary.purity(gem).orElse(LapGrid.Purity.CRACKED);
        LapGrid.Style style = Lapidary.gemId(gem).map(LapTable::style).orElse(LapGrid.Style.FACET);
        gem.set(Lapidary.CUT.get(), new GemCut(LapGrid.Cut.of(purity, style), ForgeQuality.PLAIN, PixelMask.EMPTY, ""));
        return gem;
    }
}
