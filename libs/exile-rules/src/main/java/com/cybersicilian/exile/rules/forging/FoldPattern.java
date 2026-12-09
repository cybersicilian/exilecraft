package com.cybersicilian.exile.rules.forging;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import java.util.Locale;

/**
 * The pattern a fold leaves in a forged part (#302): the second metal's layers, drawn as the darker pixels of the
 * part's sprite. Damascus shows as diagonal waves, mokume-gane as rings out from the middle of the piece. A fold is named
 * by its pattern, so the client draws it from the work alone, without the server's data.
 */
public enum FoldPattern {
    /** Two steels folded and drawn: wavy diagonal bands. */
    DAMASCUS,
    /** Copper with silver or gold: rings, as a stack of sheets ground through. */
    MOKUME_GANE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The pattern named {@code id}; Damascus for an id with no pattern of its own. */
    public static FoldPattern of(String id) {
        for (FoldPattern p : values()) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return DAMASCUS;
    }

    /** The darker layer's pixels across {@code piece}. */
    public PixelMask bands(PixelMask piece) {
        PixelMask out = PixelMask.EMPTY;
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (piece.has(x, y) && dark(x, y)) {
                    out = out.with(x, y);
                }
            }
        }
        return out;
    }

    private boolean dark(int x, int y) {
        return switch (this) {
            case DAMASCUS -> Math.floorMod(x + y + (x / 3) % 2, 4) < 2;   // diagonals that kink every third column
            case MOKUME_GANE -> {
                int dx = 2 * x - 15;
                int dy = 2 * y - 15;
                yield ((int) Math.sqrt(dx * dx + dy * dy) / 5) % 2 == 0;   // rings 2.5 px wide about the middle
            }
        };
    }
}
