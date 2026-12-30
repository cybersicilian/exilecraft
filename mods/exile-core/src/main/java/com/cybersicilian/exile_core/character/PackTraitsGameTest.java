package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.survey.Survey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the same facts used by both positive and negative trigger terms. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PackTraitsGameTest {
    private PackTraitsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "pack_materials")
    public static void kitAndHandAreDifferentChecks(GameTestHelper h) {
        var p = MockPlayers.join(h, "pack_roles");
        try {
            var inventory = p.getInventory();
            inventory.clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            var empty = new FlawFacts(p);
            h.assertFalse(empty.test("rod") || empty.test("shears") || empty.test("rope")
                    || empty.test("paper") || empty.test("gem"), "ordinary dirt cannot satisfy the kit");
            inventory.setItem(10, new ItemStack(RoleMaterials.PARCHMENT.get()));
            h.assertTrue(new FlawFacts(p).test("paper"), "parchment supports study");
            h.assertFalse(new FlawFacts(p).test("map"), "blank parchment cannot replace a map");
            inventory.setItem(11, new ItemStack(Survey.BRASS_COMPASS.get()));
            inventory.setItem(12, new ItemStack(Items.CLOCK));
            inventory.setItem(13, new ItemStack(Items.WRITABLE_BOOK));
            var traveller = new FlawFacts(p);
            h.assertTrue(traveller.test("compass") && traveller.test("clock") && traveller.test("reference"),
                    "survey instrument, timepiece and book");
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("exile_wilderness:atlas")).ifPresent(atlas -> {
                inventory.setItem(14, new ItemStack(atlas));
                h.assertTrue(new FlawFacts(p).test("map"), "atlas counts as a map");
                h.assertFalse(RoleMaterials.blankSheet(inventory.getItem(14)), "atlas cannot be spent as paper");
            });
            for (String id : new String[]{"minecraft:fishing_rod", "tconstruct:fishing_rod",
                    "minecraft:shears", "tconstruct:kama"}) {
                var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id));
                if (item.isEmpty()) continue; // the Core-only suite does not install Tinkers
                String key = id.endsWith("fishing_rod") ? "rod" : "shears";
                inventory.setItem(11, new ItemStack(item.get()));
                var carried = new FlawFacts(p);
                h.assertTrue(carried.test(key) && !carried.test(key + "_hand"), "packed " + id);
                inventory.setItem(11, ItemStack.EMPTY);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item.get()));
                h.assertTrue(new FlawFacts(p).test(key + "_hand"), "held " + id);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                if (key.equals("rod")) {
                    p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item.get()));
                    var off = new FlawFacts(p);
                    h.assertTrue(off.test(key) && off.test(key + "_hand"), "offhand " + id);
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                }
            }
            var cord = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("exile_tinkers:cordage"));
            cord.ifPresent(item -> {
                inventory.setItem(12, new ItemStack(item));
                h.assertTrue(new FlawFacts(p).test("rope"), "plant cord counts for travel and climbing");
            });
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
