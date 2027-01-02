package com.cybersicilian.exile_core.progress;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CreativeContentsTest {
    @BeforeAll static void items() {
        if (net.neoforged.fml.loading.LoadingModList.get() == null)
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void categoryHomes() {
        assertSame(CreativeSections.TRAVEL, CreativeContents.category("spruce_chest_boat"));
        assertSame(CreativeSections.TRAVEL, CreativeContents.category("brass_raft"));
        assertSame(CreativeSections.TRAVEL, CreativeContents.category("spyglass"));
        assertSame(CreativeSections.MUSIC, CreativeContents.category("music_disc_cat"));
        assertSame(CreativeModeTabs.REDSTONE_BLOCKS, CreativeContents.category("detector_rail"));
        assertSame(CreativeModeTabs.FOOD_AND_DRINKS, CreativeContents.category("milk_bucket"));
        assertSame(CreativeModeTabs.NATURAL_BLOCKS, CreativeContents.category("axolotl_bucket"));
        assertSame(CreativeModeTabs.INGREDIENTS, CreativeContents.category("ender_pearl"));
    }

    @Test void allTabsRespectLedgerAndKeepDistinctSurvivors() throws Exception {
        var data = Path.of("../../datapacks/exile-progression/data");
        var file = data.resolve("c/tags/item/hidden_from_recipe_viewers.json");
        var ids = new HashSet<String>();
        for (var row : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("values"))
            ids.add(row.getAsJsonObject().get("id").getAsString());
        var allowed = data.resolve("exile_core/tags/item/creative_only.json");
        for (var row : JsonParser.parseString(Files.readString(allowed)).getAsJsonObject().getAsJsonArray("values"))
            ids.remove(row.getAsJsonObject().get("id").getAsString());
        assertFalse(ids.contains("create:creative_motor"));
        var cuts = data.resolve("exile_core/exile/recipe_rules/ledger_cuts.json");
        for (var id : JsonParser.parseString(Files.readString(cuts)).getAsJsonObject().getAsJsonArray("remove_outputs"))
            assertTrue(ids.contains(id.getAsString()), id.getAsString());
        var tabs = BuiltInRegistries.CREATIVE_MODE_TAB;
        var tools = tabs.getOrThrow(CreativeModeTabs.TOOLS_AND_UTILITIES);
        var combat = tabs.getOrThrow(CreativeModeTabs.COMBAT);
        var functional = tabs.getOrThrow(CreativeModeTabs.FUNCTIONAL_BLOCKS);
        var ingredients = tabs.getOrThrow(CreativeModeTabs.INGREDIENTS);
        var search = CreativeModeTabs.searchTab();
        var bucket = new ItemStack(Items.BUCKET);
        var named = bucket.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Distinct"));
        var milk = new ItemStack(Items.MILK_BUCKET);
        var rail = new ItemStack(Items.RAIL);
        var helmet = new ItemStack(Items.IRON_HELMET);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        var pick = new ItemStack(Items.IRON_PICKAXE);
        var observer = new ItemStack(Items.OBSERVER);
        var samples = List.of(bucket, named, milk, rail, helmet, sword, pick, observer);
        try {
            tools.getDisplayItems().addAll(List.of(pick, bucket, named, rail));
            combat.getDisplayItems().addAll(List.of(helmet, sword, rail.copy()));
            tools.getSearchTabDisplayItems().add(milk);
            ingredients.getDisplayItems().addAll(List.of(bucket.copy(), observer));
            search.getDisplayItems().addAll(samples);
            search.getSearchTabDisplayItems().addAll(samples);
            for (int pass = 0; pass < 2; pass++)
                CreativeContents.rebuild(s -> ids.contains(BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
            assertFalse(tools.shouldDisplay());
            assertFalse(combat.shouldDisplay());
            assertTrue(tools.getSearchTabDisplayItems().isEmpty());
            assertFalse(ingredients.getDisplayItems().contains(observer));
            assertTrue(ingredients.getDisplayItems().contains(bucket));
            assertFalse(functional.getDisplayItems().contains(bucket));
            assertTrue(functional.getDisplayItems().contains(named));
            var food = tabs.getOrThrow(CreativeModeTabs.FOOD_AND_DRINKS);
            assertTrue(food.contains(milk));
            assertFalse(food.getDisplayItems().contains(milk));
            assertTrue(tabs.getOrThrow(CreativeModeTabs.REDSTONE_BLOCKS).getDisplayItems().contains(rail));
            for (var item : samples) {
                boolean kept = List.of(bucket, named, milk, rail).contains(item);
                assertEquals(kept, search.contains(item), item.toString());
                assertEquals(kept, search.getDisplayItems().contains(item), item.toString());
            }
        } finally {
            for (var tab : tabs) for (var sample : samples) {
                tab.getDisplayItems().remove(sample);
                tab.getSearchTabDisplayItems().remove(sample);
            }
        }
    }
}
