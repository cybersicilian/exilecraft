package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile.rules.artifact.ArtRecipe;
import com.cybersicilian.exile.rules.artifact.ArtSlot;
import com.cybersicilian.exile.rules.artifact.ArtSprite;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for {@link HeirloomSprite}: recipe parsing, ARGB/ABGR conversion, form fallback, and edge extrusion (#3286). */
class HeirloomSpriteTest {
    @Test
    void argbAndAbgrRoundTrip() {
        int argb = 0xCC123456;
        int abgr = HeirloomSprite.argbToAbgr(argb);
        assertEquals(0xCC563412, abgr);
        assertEquals(argb, HeirloomSprite.abgrToArgb(abgr));
    }

    @Test
    void recipeAndFormParseFromLibraryIds() {
        List<String> ids = List.of("crown/wear/worn", "crown/setting/silver", "crown/gem/ruby", "crown/engraving/star_2");
        assertEquals(Optional.of("crown"), HeirloomSprite.formOf(ids));
        Optional<ArtRecipe> recipe = HeirloomSprite.recipeOf(ids);
        assertTrue(recipe.isPresent());
        // Layers are ordered bottom-first by ArtSlot regardless of input order.
        List<ArtSlot> slots = recipe.get().layers().stream().map(ArtRecipe.Layer::slot).toList();
        assertEquals(ArtSlot.WEAR, slots.get(slots.size() - 1));
        assertEquals(ArtSlot.BODY, slots.get(0));
        assertTrue(HeirloomSprite.recipeOf(List.of("crown/band/silver")).isEmpty());
        assertTrue(HeirloomSprite.recipeOf(List.of()).isEmpty());
        assertTrue(HeirloomSprite.recipeOf(List.of("crown/setting/silver", "crown/unknown/x")).isEmpty());
        assertTrue(HeirloomSprite.recipeOf(List.of("crown/setting/Invalid")).isEmpty());
        assertTrue(HeirloomSprite.formOf(List.of()).isEmpty());
    }

    @Test
    void extrusionEdgesMatchOpaquePixelPerimeter() {
        int[] px = new int[ArtSprite.SIZE * ArtSprite.SIZE];
        assertFalse(HeirloomSprite.hasOpaque(px));
        assertEquals(0, HeirloomSprite.edges(px).size());

        // Single opaque pixel -> 4 exposed edges
        px[5 * ArtSprite.SIZE + 5] = 0xFFFFFFFF;
        assertTrue(HeirloomSprite.hasOpaque(px));
        assertEquals(4, HeirloomSprite.edges(px).size());

        // 2x2 solid square -> 8 exposed edges
        px[5 * ArtSprite.SIZE + 6] = 0xFFFFFFFF;
        px[6 * ArtSprite.SIZE + 5] = 0xFFFFFFFF;
        px[6 * ArtSprite.SIZE + 6] = 0xFFFFFFFF;
        assertEquals(8, HeirloomSprite.edges(px).size());
    }
}
