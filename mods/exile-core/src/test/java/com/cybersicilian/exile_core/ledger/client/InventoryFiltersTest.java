package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Known;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class InventoryFiltersTest {
    @BeforeAll static void items() { RecipeMethodsTest.items(); }

    private static List<Item> results(InventoryFilters filters) {
        var stock = List.of(Items.BREAD, Items.IRON_PICKAXE, Items.BRICKS, Items.WATER_BUCKET, Items.BUCKET)
                .stream().map(ItemStack::new).map(ItemThing::of).map(Catalogue::words).toList();
        return filters.scan(stock, false).found(Long.MAX_VALUE).stream().map(row -> row.thing.stack().getItem()).toList();
    }

    @Test void kindsMatchStockIncludingOnlyFilledBuckets() {
        var nearby = new InventoryFilters();
        assertEquals(CataloguePage.FILTERS.size(), InventoryFilters.COUNT);
        assertFalse(nearby.active());
        assertEquals(5, results(nearby).size());
        var expected = List.of(Items.IRON_PICKAXE, Items.BREAD, Items.BRICKS, Items.WATER_BUCKET);
        for (int i = 0; i < expected.size(); i++) {
            nearby.toggle(i);
            assertEquals(List.of(expected.get(i)), results(nearby));
            nearby.toggle(i);
        }
    }

    @Test void combinedSearchAndDiscoverySwitchAreIndependentOfRecipes() {
        var nearby = new InventoryFilters();
        var recipes = InventoryFilters.RECIPES;
        var before = recipes.typed();
        try {
            Known.await();
            nearby.toggle(0);
            nearby.toggle(1);
            nearby.toggle(5);
            assertEquals(List.of(Items.BREAD, Items.IRON_PICKAXE), results(nearby));
            nearby.edit("&iron -&bucket | &brick");
            assertEquals(List.of(Items.IRON_PICKAXE), results(nearby));
            nearby.toggle(4);
            assertTrue(results(nearby).isEmpty());
            Known.forget();
            assertEquals(List.of(Items.IRON_PICKAXE), results(nearby));
            nearby.clear();
            assertFalse(nearby.active());
            assertEquals(before, recipes.typed());
            assertEquals(5, results(nearby).size());
        } finally {
            Known.forget();
        }
    }
}
