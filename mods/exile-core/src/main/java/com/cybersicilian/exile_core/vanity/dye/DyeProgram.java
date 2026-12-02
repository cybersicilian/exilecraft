package com.cybersicilian.exile_core.vanity.dye;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * How a dyed piece is drawn: the eighteen programs of {@code docs/progression/dyes.json} "programs", in its order. The
 * shader ({@code exile_core:rendertype_dyed_armor}) switches on the ordinal, so the order here is the shader's numbering.
 */
public enum DyeProgram implements StringRepresentable {
    TINT(true, false, 0f), BRIGHT, DEEP, AGED, LUSTRE, BLEND(true, false, 0f), GLOW, FLOW, EMBER(false, false, 1.4f),
    STARS(false, false, 0.6f), PHASE(false, true, 1f), SHADE, INVERT, OOZE(false, false, 0.7f), DRIFT, FROST, SHEEN,
    STATUS(true, false, 0f);

    public static final Codec<DyeProgram> CODEC = StringRepresentable.fromEnum(DyeProgram::values);

    /** The colour comes per vertex (a plain dye, a blend's gradient, a status reading), not from the palette. */
    public final boolean vertex;
    /** Drawn see-through: blended, sorted. */
    public final boolean translucent;
    /** How fast its animation runs (0 for the still ones). */
    public final float speed;

    DyeProgram() { this(false, false, 1f); }

    DyeProgram(boolean vertex, boolean translucent, float speed) {
        this.vertex = vertex;
        this.translucent = translucent;
        this.speed = speed;
    }

    @Override
    public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
}
