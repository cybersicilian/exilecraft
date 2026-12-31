package com.cybersicilian.exile_core.ui.client.dusk;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PixelMarkTest {
    @Test void everyDestinationHasValidNativeArtwork() {
        assertTrue(CivicGlyph.values().length > 0);
        for (var mark : CardGlyph.values()) assertNotNull(mark.mark);
        assertEquals(CardGlyph.SIZE, CivicGlyph.SIZE);
    }

    @Test void rejectTruncatedAndUnknownInks() {
        assertThrows(IllegalArgumentException.class, () -> new PixelMark(0, 1, "##"));
        String[] rows = new String[11];
        Arrays.fill(rows, ".#".repeat(5) + "+");
        assertDoesNotThrow(() -> new PixelMark(0, 1, rows));
        rows[10] = "#..";
        assertThrows(IllegalArgumentException.class, () -> new PixelMark(0, 1, rows));
        rows[10] = "..........!";
        assertThrows(IllegalArgumentException.class, () -> new PixelMark(0, 1, rows));
    }
}
