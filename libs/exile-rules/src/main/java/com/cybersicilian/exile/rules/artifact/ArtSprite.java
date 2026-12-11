package com.cybersicilian.exile.rules.artifact;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Assembles an artifact's sprite from its {@link ArtRecipe} and the parts library (docs/realms.md R9, #1425). Pure and
 * deterministic: the same recipe and library give the same pixels, so a client draws it offline with no image model.
 *
 * <p>Each library part is a {@link #SIZE}x{@link #SIZE} square of ARGB pixels (row by row, top left first) with the
 * part already in place on its form's layout. Layers stack bottom first; a part is drawn over what is beneath it. An
 * overlay ({@link ArtSlot#overlay()}: engraving, wear) is clipped to the ink beneath, so a mark never spills past the
 * object it is cut into. A part the library lacks takes its {@link ArtLibrary#fallback}, else it is left out and
 * named in {@link Sprite#missing}.
 */
public final class ArtSprite {
    /** A sprite's side, in pixels: an item icon's. */
    public static final int SIZE = 16;

    private ArtSprite() {}

    /** Where the parts come from: a part's pixels by its library id, if the library has it. */
    @FunctionalInterface
    public interface Parts {
        Optional<int[]> get(String id);
    }

    /**
     * An assembled sprite.
     *
     * @param argb    {@link #SIZE}x{@link #SIZE} ARGB pixels, row by row
     * @param missing the parts neither the library nor a fallback had, in layer order
     */
    public record Sprite(int[] argb, List<String> missing) {
        public Sprite {
            argb = argb.clone();
            missing = List.copyOf(missing);
        }

        /** Whether every layer was drawn. */
        public boolean whole() { return missing.isEmpty(); }

        @Override
        public int[] argb() { return argb.clone(); }
    }

    /** The recipe's layers stacked from the library. */
    public static Sprite compose(ArtRecipe recipe, Parts parts) {
        int[] out = new int[SIZE * SIZE];
        List<String> missing = new ArrayList<>();
        for (ArtRecipe.Layer layer : recipe.layers()) {
            Optional<int[]> px = parts.get(layer.part()).or(() -> ArtLibrary.fallback(layer.part()).flatMap(parts::get));
            if (px.isEmpty()) {
                missing.add(layer.part());
                continue;
            }
            int[] src = px.get();
            if (src.length != out.length)
                throw new IllegalArgumentException(layer.part() + " is " + src.length + " pixels, not " + out.length);
            boolean clip = layer.slot().overlay();
            for (int i = 0; i < out.length; i++) {
                if (clip && alpha(out[i]) == 0) continue;
                out[i] = over(src[i], out[i]);
            }
        }
        return new Sprite(out, missing);
    }

    /** {@code src} drawn over {@code dst}, straight (not premultiplied) alpha. */
    static int over(int src, int dst) {
        int sa = alpha(src);
        if (sa == 255) return src;
        if (sa == 0) return dst;
        int da = alpha(dst);
        int oa = sa + da * (255 - sa) / 255;
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int s = src >>> shift & 0xFF, d = dst >>> shift & 0xFF;
            int c = (s * sa + d * da * (255 - sa) / 255) / oa;
            rgb |= c << shift;
        }
        return oa << 24 | rgb;
    }

    private static int alpha(int argb) { return argb >>> 24; }
}
