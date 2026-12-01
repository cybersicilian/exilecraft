package com.cybersicilian.exile_core.paint;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;

/**
 * What a pot of paint holds (its {@code exile_core:paint} component, docs/dyes.md § Paint): one of the 16 dye colours,
 * which replaces a block's colour, or one of the two coats, which adds to it. Saved by name ({@code red},
 * {@code glow_coat}), as tools/progression/gen_dyes.py writes the recipes.
 */
public enum PaintKind implements StringRepresentable {
    WHITE, ORANGE, MAGENTA, LIGHT_BLUE, YELLOW, LIME, PINK, GRAY, LIGHT_GRAY, CYAN, PURPLE, BLUE, BROWN, GREEN, RED, BLACK,
    GLOW_COAT, GHOST_COAT;

    public static final Codec<PaintKind> CODEC = StringRepresentable.fromEnum(PaintKind::values);
    public static final StreamCodec<ByteBuf, PaintKind> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);

    /** The Glow Coat's liquid: a pale green-white, as glow lichen and glow ink. */
    private static final int GLOW_LIQUID = 0xFFDCF5CC;
    /** The Ghost Coat's: a pale grey, see-through (the item colour's alpha is drawn). */
    private static final int GHOST_LIQUID = 0x99C8CDD2;

    /** The dye colour this paint lays on, or null for a coat. Declared in {@link DyeColor}'s id order. */
    @Nullable
    public DyeColor dye() { return ordinal() < 16 ? DyeColor.byId(ordinal()) : null; }

    public static PaintKind of(DyeColor dye) { return values()[dye.getId()]; }

    /** A block's paint after this pot is used on it: a colour replaces its colour, a coat is added. */
    public int applyTo(int paint) {
        return switch (this) {
            case GLOW_COAT -> Paint.withGlow(paint, true);
            case GHOST_COAT -> Paint.withGhost(paint, true);
            default -> Paint.recolour(paint, Paint.colour(dye()));
        };
    }

    /** The pot's liquid as drawn (ARGB): the dye's colour, or the coat's own. */
    public int liquid() {
        return switch (this) {
            case GLOW_COAT -> GLOW_LIQUID;
            case GHOST_COAT -> GHOST_LIQUID;
            default -> 0xFF000000 | dye().getTextureDiffuseColor();
        };
    }

    public String langKey() { return "item.exile_core.paint." + getSerializedName(); }

    @Override
    public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
