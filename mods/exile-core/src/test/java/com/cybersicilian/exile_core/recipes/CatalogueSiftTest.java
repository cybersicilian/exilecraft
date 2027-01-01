package com.cybersicilian.exile_core.recipes;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.recipes.Query;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class CatalogueSiftTest {
    private record Token(String key) implements Thing {
        public ResourceLocation id() { return ResourceLocation.parse(key); }
        public Component name() { return Component.literal(key); }
        public List<Component> tooltip() { return List.of(); }
        public Stream<ResourceLocation> tags() { return Stream.of(ResourceLocation.parse("test:metals")); }
        public long amount() { return 1; }
        public Thing times(long amount) { return this; }
        public void draw(GuiGraphics g, int x, int y) {}
    }

    @Test void aSearchResumesWhileTheInventoryIndexGrows() {
        var items = new ArrayList<Catalogue.Entry>();
        var plate = Catalogue.words(new Token("test:iron_plate"));
        var rod = Catalogue.words(new Token("test:iron_rod"));
        items.add(plate);
        var scan = new Catalogue.Sift(items, Query.of("iron #metals"));
        assertTrue(scan.found(0).isEmpty());
        assertFalse(scan.done());
        assertEquals(List.of(plate), scan.found(Long.MAX_VALUE));
        assertTrue(scan.done());
        items.add(Catalogue.words(new Token("test:gold_plate")));
        items.add(rod);
        assertFalse(scan.done());
        assertEquals(List.of(plate, rod), scan.found(Long.MAX_VALUE));
        assertTrue(scan.over(items));
        assertFalse(scan.over(List.copyOf(items)));
        Catalogue.reload();
        assertFalse(scan.over(items));
    }
}
