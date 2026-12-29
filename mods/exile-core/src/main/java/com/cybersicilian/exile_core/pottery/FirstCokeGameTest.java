package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.smelting.SmeltingRegistry;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** First iron must be reachable without a shaft that is already hot. Run with the progression pack. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FirstCokeGameTest {
    private FirstCokeGameTest() {}

    private static void load(ServerPlayer player, BlockPos clicked) {
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(clicked.above()), Direction.UP, clicked, false);
        new PotteryEvents().onUseBlock(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, clicked, hit));
    }

    @GameTest(template = "room7")
    public static void cassiteriteFeedsTheShaft(GameTestHelper helper) {
        var dust = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("chemlib:tin_oxide_dust"));
        if (dust.isEmpty()) {
            ExileCore.LOGGER.warn("Cassiterite route needs ChemLib");
            helper.succeed();
            return;
        }
        var piece = new ItemStack(dust.get());
        var metal = KilnRecipes.metal(helper.getLevel(), piece);
        helper.assertTrue(!KilnRecipes.firable(helper.getLevel(), piece, true), "Tin is ore, not pottery");
        helper.assertTrue(metal.getCount() == 1 &&
                BuiltInRegistries.ITEM.getKey(metal.getItem()).equals(ResourceLocation.parse("chemlib:tin_ingot")),
                "The blast shaft must reduce a piece of cassiterite to one ingot");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void fireWindowGlass(GameTestHelper helper) {
        var sand = new ItemStack(Items.SAND);
        for (boolean built : new boolean[] {false, true}) {
            var firing = KilnRecipes.firing(helper.getLevel(), sand, built);
            helper.assertTrue(firing != null && firing.result().equals(BuiltInRegistries.ITEM.getKey(Items.GLASS))
                    && firing.count() == 1 && firing.ticks() == 8000, "Ordinary sand should make clear glass");
        }
        if (BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("immersive_weathering:vitrified_sand")).isPresent()) {
            var glass = KilnRecipes.metal(helper.getLevel(), sand);
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(glass.getItem())
                    .equals(ResourceLocation.parse("immersive_weathering:vitrified_sand")), "The shaft lost vitrified sand");
        }
        helper.assertTrue(!KilnRecipes.firable(helper.getLevel(), new ItemStack(Items.RAW_IRON), true),
                "The named glass route must leave raw iron in the shaft");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void fireChorusForPurpur(GameTestHelper helper) {
        var fired = KilnRecipes.firing(helper.getLevel(), new ItemStack(Items.CHORUS_FRUIT), true);
        helper.assertTrue(fired != null && fired.result().equals(BuiltInRegistries.ITEM.getKey(Items.POPPED_CHORUS_FRUIT))
                && fired.count() == 1 && fired.ticks() == 8000, "A kiln must pop a single chorus fruit");
        helper.assertTrue(!KilnRecipes.firable(helper.getLevel(), new ItemStack(Items.BEEF), true),
                "The named exception must not route food into a kiln");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void coalAsChargeAndAsFuel(GameTestHelper helper) {
        var coke = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("tfmg:coal_coke"));
        if (coke.isEmpty()) {
            ExileCore.LOGGER.warn("First coke test skipped because coal coke is absent");
            helper.succeed();
            return;
        }
        BlockPos pit = new BlockPos(2, 2, 2);
        for (Direction d : Direction.values()) if (d != Direction.UP) helper.setBlock(pit.relative(d), Blocks.STONE);
        helper.setBlock(pit.above(2), Blocks.STONE);
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.fromString("ec957ad8-e7eb-40a7-b706-85d73a0eecd8"), "first_coke"));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        ItemStack coal = new ItemStack(Items.COAL, 3);
        p.setItemInHand(InteractionHand.MAIN_HAND, coal);
        BlockPos at = helper.absolutePos(pit);
        p.setShiftKeyDown(false);
        load(p, at.below());
        helper.assertTrue(helper.getLevel().isEmptyBlock(at) && coal.getCount() == 3, "Ordinary use started a pit");
        p.setShiftKeyDown(true);
        load(p, at.below());
        load(p, at);
        p.setShiftKeyDown(false);
        if (!(helper.getLevel().getBlockEntity(at) instanceof PitKilnBlockEntity kiln)) {
            helper.fail("A coal charge must be able to start a pit at the first floor");
            return;
        }
        helper.assertTrue(coal.getCount() == 1 && kiln.energy() == 0, "Sneak-use must load two pieces before any fuel");
        helper.assertTrue(kiln.offer(Worker.of(p), new ItemStack(Items.WHEAT)), "Missing kindling");
        helper.assertTrue(kiln.offer(Worker.of(p), coal) && coal.isEmpty(), "Ordinary coal must still fuel the pit");
        helper.assertTrue(kiln.light(p) && kiln.burnLeft() == 8000, "First coke did not light at the pit rate");
        kiln.fire();
        for (int i = 0; i < 2; i++) {
            ItemStack one = kiln.takePiece();
            helper.assertTrue(one.is(coke.get()) && one.getCount() == 1 && one.is(SmeltingRegistry.BLAST_FUELS),
                    "Each charge must yield exactly one usable shaft fuel");
        }
        helper.assertTrue(kiln.pieces().stream().allMatch(ItemStack::isEmpty), "Fuel was counted as a third charge");
        helper.succeed();
    }
}
