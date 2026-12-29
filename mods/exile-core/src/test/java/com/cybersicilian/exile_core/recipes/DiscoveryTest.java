package com.cybersicilian.exile_core.recipes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DiscoveryTest {
    @Test
    void replacementForgetsAndDeltasOnlyAdd() {
        var first = ResourceLocation.fromNamespaceAndPath("test", "first");
        var second = ResourceLocation.fromNamespaceAndPath("test", "second");
        try {
            Known.learn(new Met.Sync(true, List.of(first.toString())));
            int snapshot = Known.snapshot();
            int edition = RecipeBook.edition();
            int catalogue = Catalogue.generation();
            assertTrue(Known.knowsItem(first));
            assertFalse(Known.knowsItem(second));

            Known.learn(new Met.Sync(false, List.of(first.toString())));
            assertEquals(edition, RecipeBook.edition());
            assertEquals(catalogue, Catalogue.generation());

            Known.learn(new Met.Sync(false, List.of(second.toString())));
            assertTrue(Known.knowsItem(first));
            assertTrue(Known.knowsItem(second));
            assertEquals(snapshot, Known.snapshot());
            assertNotEquals(edition, RecipeBook.edition());
            assertNotEquals(catalogue, Catalogue.generation());

            Known.learn(new Met.Sync(true, List.of(second.toString())));
            assertFalse(Known.knowsItem(first));
            assertTrue(Known.knowsItem(second));
            assertNotEquals(snapshot, Known.snapshot());
        } finally {
            Known.forget();
        }
    }

    @Test
    void previewEndsEvenWhenAPluginFails() {
        assertFalse(Known.previewing());
        assertThrows(IllegalStateException.class, () -> Known.preview(() -> {
            assertTrue(Known.preview(Known::previewing));
            assertTrue(Known.previewing());
            throw new IllegalStateException();
        }));
        assertFalse(Known.previewing());
    }
}
