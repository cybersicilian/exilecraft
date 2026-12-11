package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Steeping's done criteria (#3060, {@link Steeping}): garlic used on a cauldron of plain water steeps into pure salt
 * ({@code steeping/pure_salt.json}: up to four garlic, four salt each), the rest of the stack stays in hand, and the
 * water drops by a third; an item no recipe takes is not a steeping use, so the cauldron's other uses still get it.
 * Skipped when Vampirism (the salt) or a garlic is absent from the pack being tested.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SteepingGameTest {
    private static final TagKey<Item> GARLIC = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "crops/garlic"));
    private static final ResourceLocation PURE_SALT = ResourceLocation.fromNamespaceAndPath("vampirism", "pure_salt");

    private SteepingGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "steeping", timeoutTicks = 40)
    public static void garlicSteepsInPlainWaterIntoPureSalt(GameTestHelper h) {
        Item salt = BuiltInRegistries.ITEM.getOptional(PURE_SALT).orElse(null);
        Item garlic = null;
        for (Holder<Item> held : BuiltInRegistries.ITEM.getTagOrEmpty(GARLIC)) { garlic = held.value(); break; }
        if (salt == null || garlic == null) {
            ExileCore.LOGGER.warn("Steeping GameTest skipped: no {} or no #{} here", PURE_SALT, GARLIC.location());
            h.succeed();
            return;
        }
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, AlchemyRegistry.CAULDRON.get());
        ServerPlayer p = MockPlayers.join(h, "exile_steeping");
        try {
            AlchemistCauldronBlockEntity pot = (AlchemistCauldronBlockEntity) h.getBlockEntity(at);
            h.assertTrue(pot.fillWater(), "the cauldron takes a bucket of water");
            h.assertTrue(pot.plainWater() && pot.waterLevels() == AlchemistCauldronBlockEntity.WATER_FULL, "the cauldron holds plain water to the brim");

            ItemStack stick = new ItemStack(Items.STICK, 3);
            h.assertFalse(Steeping.steep(p, pot, stick, h.absolutePos(at)), "no recipe steeps a stick");
            h.assertTrue(stick.getCount() == 3 && pot.waterLevels() == AlchemistCauldronBlockEntity.WATER_FULL, "a refused stick leaves hand and pot alone");

            ItemStack hand = new ItemStack(garlic, 6);
            h.assertTrue(Steeping.steep(p, pot, hand, h.absolutePos(at)), "garlic steeps in plain water");
            h.assertTrue(hand.getCount() == 2, "four garlic go in (the recipe's most), two stay in hand, not " + hand.getCount());
            int made = p.getInventory().countItem(salt);
            h.assertTrue(made == 16, "four garlic make sixteen pure salt, not " + made);
            h.assertTrue(pot.plainWater() && pot.waterLevels() == AlchemistCauldronBlockEntity.WATER_FULL - 1, "the water drops by a third");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
            h.setBlock(at, Blocks.AIR);
        }
    }
}
