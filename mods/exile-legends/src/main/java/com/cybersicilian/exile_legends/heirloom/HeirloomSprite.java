package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile.rules.artifact.ArtLibrary;
import com.cybersicilian.exile.rules.artifact.ArtRecipe;
import com.cybersicilian.exile.rules.artifact.ArtSlot;
import com.cybersicilian.exile.rules.artifact.ArtSprite;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure assembly and extrusion helpers for {@code exile_legends:heirloom} (#3286, part of #1425): turns the
 * {@code exile_artifact_art} parts list into an {@link ArtRecipe}, converts between {@link ArtSprite}'s ARGB pixels
 * and Minecraft {@code NativeImage}'s ABGR pixels, and computes the exposed edge quads of an extruded 16x16 item
 * sprite. No client or rendering types, so unit tests verify every step directly.
 */
public final class HeirloomSprite {
    /** Exposed pixel edge direction on a 16x16 sprite face. */
    public enum Side {
        LEFT(-1, 0),
        RIGHT(1, 0),
        TOP(0, -1),
        BOTTOM(0, 1);

        public final int dx;
        public final int dy;

        Side(int dx, int dy) {
            this.dx = dx;
            this.dy = dy;
        }
    }

    /** One exposed side edge of opaque pixel {@code (x, y)} on the extruded sprite. */
    public record Edge(int x, int y, Side side) {}

    private HeirloomSprite() {}

    /** Builds a complete recipe, rejecting malformed ids instead of rendering a partial item. */
    public static Optional<ArtRecipe> recipeOf(List<String> ids) {
        if (ids == null || ids.isEmpty()) return Optional.empty();
        List<ArtRecipe.Layer> layers = new ArrayList<>(ids.size());
        for (String id : ids) {
            if (id == null || !id.matches("[a-z0-9_.-]+/[a-z0-9_.-]+/[a-z0-9_.-]+")) return Optional.empty();
            try {
                ArtSlot slot = ArtLibrary.slot(id);
                layers.add(new ArtRecipe.Layer(slot, id));
            } catch (IllegalArgumentException ignored) {
                return Optional.empty();
            }
        }
        return layers.isEmpty() ? Optional.empty() : Optional.of(new ArtRecipe(layers));
    }

    /** The form name ({@code crown}, {@code ring}, {@code chalice}, {@code banner}, ...) from the first valid part id. */
    public static Optional<String> formOf(List<String> ids) {
        if (ids == null) return Optional.empty();
        for (String id : ids) {
            if (id == null) continue;
            int slash = id.indexOf('/');
            if (slash > 0) return Optional.of(id.substring(0, slash));
        }
        return Optional.empty();
    }

    /** Converts packed {@code 0xAARRGGBB} to {@code NativeImage}'s {@code 0xAABBGGRR}. */
    public static int argbToAbgr(int argb) {
        return (argb & 0xFF00FF00) | ((argb >>> 16) & 0xFF) | ((argb & 0xFF) << 16);
    }

    /** Converts {@code NativeImage}'s {@code 0xAABBGGRR} to packed {@code 0xAARRGGBB}. */
    public static int abgrToArgb(int abgr) {
        return argbToAbgr(abgr);
    }

    /** True when at least one pixel has non-zero alpha. */
    public static boolean hasOpaque(int[] argb) {
        for (int p : argb) {
            if ((p >>> 24) != 0) return true;
        }
        return false;
    }

    /**
     * Every exposed edge of an opaque pixel (alpha &gt; 0) whose neighbour across {@link Side} is out of bounds or
     * transparent, matching vanilla's extruded 16x16 item geometry.
     */
    public static List<Edge> edges(int[] argb) {
        int size = ArtSprite.SIZE;
        if (argb.length != size * size) {
            throw new IllegalArgumentException("expected " + (size * size) + " pixels, got " + argb.length);
        }
        List<Edge> out = new ArrayList<>();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if ((argb[y * size + x] >>> 24) == 0) continue;
                for (Side s : Side.values()) {
                    int nx = x + s.dx;
                    int ny = y + s.dy;
                    boolean exposed = nx < 0 || nx >= size || ny < 0 || ny >= size
                            || (argb[ny * size + nx] >>> 24) == 0;
                    if (exposed) out.add(new Edge(x, y, s));
                }
            }
        }
        return out;
    }
}
