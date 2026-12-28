package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The salt pan's steps (process registry: salt_pan, #2571): a bucket of seawater fills the pan, a fire beneath boils
 * it dry, and an empty hand scrapes out the salt the sea left.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SaltPanGameTest {
    /** The most random ticks the boil may take: each takes a quarter of the water half the time. */
    private static final int BOIL_TICKS = 400;

    private SaltPanGameTest() {}

    @GameTest(template = "empty")
    public static void seawaterBoilsDownToSalt(GameTestHelper helper) {
        BlockPos pan = new BlockPos(2, 2, 2);
        helper.setBlock(pan.below(), Blocks.MAGMA_BLOCK);   // the heat beneath
        helper.setBlock(pan, CampfireRegistry.SALT_PAN.get());
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(pan);
        BlockHitResult top = new BlockHitResult(Vec3.atCenterOf(abs).add(0, -0.25, 0), Direction.UP, abs, false);
        ServerPlayer p = MockPlayers.join(helper, "salter");
        try {
            // 1: a bucket of water, drawn in a salt-water biome, fills the pan with seawater
            ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
            p.setItemInHand(InteractionHand.MAIN_HAND, bucket);
            Arena.inBiome(helper, Biomes.OCEAN, 8, () ->
                    p.gameMode.useItemOn(p, level, bucket, InteractionHand.MAIN_HAND, top));
            BlockState filled = helper.getBlockState(pan);
            if (filled.getValue(SaltPanBlock.WATER) != CampRules.PAN_WATER || !filled.getValue(SaltPanBlock.SEAWATER)) {
                helper.fail("a bucket of seawater should fill the pan: " + filled);
                return;
            }
            // 2: the heat beneath boils it dry
            for (int i = 0; i < BOIL_TICKS && helper.getBlockState(pan).getValue(SaltPanBlock.WATER) > 0; i++) {
                level.getBlockState(abs).randomTick(level, abs, level.getRandom());
            }
            BlockState dry = helper.getBlockState(pan);
            if (dry.getValue(SaltPanBlock.WATER) != 0 || dry.getValue(SaltPanBlock.SALT) != CampRules.SEAWATER_SALT) {
                helper.fail("a boiled pan of seawater should be dry with " + CampRules.SEAWATER_SALT + " salt: " + dry);
                return;
            }
            // 3: an empty hand scrapes the salt out
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top);
            Item salt = SaltPanBlock.saltItem();
            if (p.getInventory().countItem(salt) != CampRules.SEAWATER_SALT || helper.getBlockState(pan).getValue(SaltPanBlock.SALT) != 0) {
                helper.fail("scraping should give " + CampRules.SEAWATER_SALT + " salt, got " + p.getInventory().countItem(salt));
                return;
            }
            helper.assertTrue(p.getInventory().countItem(AlchemyRegistry.BITTERN_RESIDUE.get()) == 1
                    && !helper.getBlockState(pan).getValue(SaltPanBlock.BITTERN), "seawater yields one bittern residue and clears it");
            // Refill a dry pan a pinch at a time, then recover the same salt with an empty hand.
            ItemStack pinch = new ItemStack(salt);
            p.setItemInHand(InteractionHand.MAIN_HAND, pinch);
            p.gameMode.useItemOn(p, level, pinch, InteractionHand.MAIN_HAND, top);
            helper.assertTrue(helper.getBlockState(pan).getValue(SaltPanBlock.SALT) == 1, "pan accepts its own salt");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top);
            helper.assertTrue(helper.getBlockState(pan).getValue(SaltPanBlock.SALT) == 0, "take the salt back");
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
