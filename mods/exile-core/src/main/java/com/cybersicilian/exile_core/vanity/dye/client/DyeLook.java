package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.vanity.dye.DyeKind;
import com.cybersicilian.exile_core.vanity.dye.DyeProgram;
import java.util.List;

/**
 * What the dye shader needs to draw one look: its program and palette (0xRRGGBB). It is the key dyed render types are
 * cached by, so every look whose colour comes per vertex (a plain dye, a blend, a status dye) shares {@link #VERTEX}.
 */
public record DyeLook(DyeProgram program, List<Integer> palette) {
    /** The shader's palette uniform: this many colours, three floats each. */
    public static final int SLOTS = DyeKind.MAX_COLOURS;
    /** Colour from the vertex, shading from the texture. */
    public static final DyeLook VERTEX = new DyeLook(DyeProgram.TINT, List.of(0xFFFFFF));

    public DyeLook {
        palette = List.copyOf(palette);
    }

    /** A kind's look; any vertex-coloured program draws as {@link #VERTEX}. */
    public static DyeLook of(DyeKind kind) {
        return kind.program().vertex ? VERTEX : new DyeLook(kind.program(), kind.colours());
    }

    /** The palette as the uniform takes it: red, green, blue in 0..1 for each of {@link #SLOTS} colours. */
    float[] uniform() {
        float[] out = new float[SLOTS * 3];
        for (int i = 0; i < SLOTS; i++) {
            int c = palette.get(Math.min(i, palette.size() - 1));
            out[i * 3] = (c >> 16 & 0xFF) / 255f;
            out[i * 3 + 1] = (c >> 8 & 0xFF) / 255f;
            out[i * 3 + 2] = (c & 0xFF) / 255f;
        }
        return out;
    }
}
