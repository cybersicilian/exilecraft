package com.cybersicilian.exile.rules.look;

import java.util.List;

/**
 * A look as layers on one player-model texture: a base (the body) and layers painted over it in order, each multiplied
 * by a tint ({@link #NO_TINT} for none). Texture ids are strings ({@code ns:textures/...png}), so this stays free of
 * Minecraft types; Exile Core's {@code LookBaker} bakes one into a single texture, and equal layers bake once. Townsfolk
 * (Exile Commons' {@code Looks}) and sleepers ({@link LookKit}) both come down to this.
 *
 * @param base the body texture, or "" for the renderer's fallback skin
 */
public record Layers(String base, List<Layer> over) {
    public static final int NO_TINT = 0xFFFFFF;

    /** One layer painted over the base: every texel the cutout test keeps, multiplied by {@code tint}. */
    public record Layer(String texture, int tint) {}

    public Layers {
        base = base == null ? "" : base;
        over = List.copyOf(over);
    }
}
