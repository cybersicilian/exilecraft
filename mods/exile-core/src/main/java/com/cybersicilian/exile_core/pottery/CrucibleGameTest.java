package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run with -PwithTinkers to exercise the pack's actual fluid tags and part item. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CrucibleGameTest {
    private CrucibleGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 1000)
    public static void coolAndRemelt(GameTestHelper h) {
        if (!ModList.get().isLoaded("tconstruct")) { h.succeed(); return; }
        BlockPos pot = new BlockPos(1, 2, 1), mouldAt = new BlockPos(3, 2, 1);
        h.setBlock(pot.below(), Blocks.STONE);
        h.setBlock(pot, PotteryRegistry.CRUCIBLE.get());
        h.setBlock(mouldAt, PotteryRegistry.PICK_HEAD_MOULD.get());
        com.cybersicilian.exile_core.gametest.BorderTicks.keep(h, pot, mouldAt);
        CrucibleBlockEntity c = h.getBlockEntity(pot);
        MouldBlockEntity mould = h.getBlockEntity(mouldAt);
        Molten batch = new Molten(ResourceLocation.parse("tconstruct:molten_copper"), 180);
        c.setMolten(batch);
        ItemStack held = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
        ServerPlayer smith = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "remelt_test"));
        h.runAfterDelay(300, () -> {
            var dial = c.dial();
            h.assertTrue(dial != null && dial.share() > 0.45 && dial.share() < 0.55
                    && dial.holds().getFirst().is(Items.SNOWBALL), "Missing cooling reading");
        });
        h.runAfterDelay(610, () -> {
            held.set(PotteryRegistry.MOLTEN.get(), c.molten());
            h.assertTrue(c.frozen() && !mould.accepts(held), "Solid metal accepted");
            mould.pour(smith, held);
            h.assertTrue(mould.empty() && c.molten().equals(held.get(PotteryRegistry.MOLTEN.get())),
                    "Cold pour changed the batch");
            h.setBlock(pot.below(), Blocks.CAMPFIRE);
        });
        h.runAfterDelay(760, () -> {
            held.set(PotteryRegistry.MOLTEN.get(), c.molten());
            var dial = c.dial();
            h.assertTrue(dial != null && dial.share() > 0.45 && dial.share() < 0.55
                    && dial.holds().getFirst().is(Items.BLAZE_POWDER) && !mould.accepts(held),
                    "Partial remelt should show heat and block pouring");
        });
        h.runAfterDelay(920, () -> {
            held.set(PotteryRegistry.MOLTEN.get(), c.molten());
            h.assertTrue(batch.equals(c.molten()) && mould.accepts(held), "Remelt lost metal or stayed locked");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void partialLiftAndShortPour(GameTestHelper h) {
        if (!ModList.get().isLoaded("tconstruct")) { h.succeed(); return; }
        ServerPlayer smith = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "grip_test"));
        smith.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        BlockPos pot = new BlockPos(1, 2, 1), mouldAt = new BlockPos(3, 2, 1);
        h.setBlock(pot.below(), Blocks.CAMPFIRE);
        h.setBlock(pot, PotteryRegistry.CRUCIBLE.get());
        h.setBlock(mouldAt.below(), Blocks.STONE);
        h.setBlock(mouldAt, PotteryRegistry.PICK_HEAD_MOULD.get());
        CrucibleBlockEntity c = h.getBlockEntity(pot);
        ResourceLocation copper = ResourceLocation.parse("tconstruct:molten_copper");
        c.setMolten(new Molten(copper, 90));
        c.addCharge(smith, new ItemStack(Items.RAW_COPPER, 2));
        BlockPos pos = c.getBlockPos();
        var block = PotteryRegistry.CRUCIBLE.get();
        var state = c.getBlockState();
        var center = net.minecraft.world.phys.Vec3.atLowerCornerOf(pos).add(0.5, 0, 0.5);
        var grip = new net.minecraft.world.phys.BlockHitResult(center.add(-5 / 16.0, 0.125, 0),
                net.minecraft.core.Direction.UP, pos, false);
        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        block.useWithoutItem(state, h.getLevel(), pos, smith, grip);
        h.assertTrue(smith.getMainHandItem().is(Items.STICK) && !c.isRemoved(), "Grip replaced the held item");
        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        block.useWithoutItem(state, h.getLevel(), pos, smith, new net.minecraft.world.phys.BlockHitResult(
                center, net.minecraft.core.Direction.UP, pos, false));
        h.assertTrue(smith.getMainHandItem().isEmpty() && !c.isRemoved(), "Looking into the mouth lifted the pot");
        block.useWithoutItem(state, h.getLevel(), pos, smith, grip);
        ItemStack held = smith.getMainHandItem();
        h.assertTrue(c.isRemoved() && smith.getInventory().countItem(Items.RAW_COPPER) == 2, "Lift lost solids");
        MouldBlockEntity mould = h.getBlockEntity(mouldAt);
        h.assertTrue(!mould.accepts(held), "Short pour advertised as sufficient");
        mould.pour(smith, held);
        h.assertTrue(mould.empty() && held.get(PotteryRegistry.MOLTEN.get()).amount() == 90, "Short pour lost metal");
        held.set(PotteryRegistry.MOLTEN.get(), new Molten(copper, 270));
        h.assertTrue(mould.accepts(held), "Full pour rejected");
        mould.pour(smith, held);
        mould.open(smith);
        mould.pour(smith, held);
        h.assertTrue(mould.filling() && mould.hot() && held.get(PotteryRegistry.MOLTEN.get()).amount() == 90,
                "Repeat use lost metal or released a hot casting");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void rawCopperToPickHead(GameTestHelper helper) {
        if (!ModList.get().isLoaded("tconstruct")) {
            helper.succeed(); // Optional dependency; the integration run must use -PwithTinkers.
            return;
        }
        BlockPos fire = new BlockPos(1, 1, 1);
        BlockPos pot = fire.above();
        BlockPos mouldPos = new BlockPos(3, 1, 1);
        helper.setBlock(fire, Blocks.CAMPFIRE);
        helper.setBlock(pot, PotteryRegistry.CRUCIBLE.get());
        helper.setBlock(mouldPos, PotteryRegistry.PICK_HEAD_MOULD.get());
        com.cybersicilian.exile_core.gametest.BorderTicks.keep(helper, pot, mouldPos);
        CrucibleBlockEntity crucible = (CrucibleBlockEntity) helper.getBlockEntity(pot);
        MouldBlockEntity mould = (MouldBlockEntity) helper.getBlockEntity(mouldPos);
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.fromString("b0d1e000-0000-4000-8000-000000002288"), "copper_test"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        ItemStack raw = new ItemStack(Items.RAW_COPPER, 2);
        crucible.addCharge(player, raw);
        if (!raw.isEmpty()) { helper.fail("Crucible did not accept two raw copper"); return; }
        var at = crucible.getBlockPos();
        var side = at.getCenter().add(0, -0.25, 0);
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var hit = helper.getLevel().clip(new net.minecraft.world.level.ClipContext(
                    side.relative(dir, 0.9), side, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            helper.assertTrue(hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                    && hit.getBlockPos().equals(at) && hit.getDirection() == dir, "Missed pot from " + dir);
        }
        helper.runAfterDelay(40, () -> {
            var dial = crucible.dial();
            helper.assertTrue(dial != null && dial.gauge() == com.cybersicilian.exile_core.cue.Cue.Gauge.PROGRESS
                    && dial.share() > 0 && dial.share() < 1 && crucible.amount() == 0, "First piece shows no progress");
        });
        helper.runAfterDelay(1210, () -> {
            var dial = crucible.dial();
            helper.assertTrue(dial != null && dial.gauge() == com.cybersicilian.exile_core.cue.Cue.Gauge.FILL
                    && dial.share() == 180.0 / CrucibleBlockEntity.CAPACITY, "Finished melt should show volume");
            ResourceLocation copper = ResourceLocation.parse("tconstruct:molten_copper");
            if (crucible.amount() != 180 || !copper.equals(crucible.fluid())) {
                helper.fail("Expected 180 mB molten copper after heating; got " + crucible.molten()); return;
            }
            ItemStack held = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
            held.set(PotteryRegistry.MOLTEN.get(), crucible.molten());
            mould.pour(player, held);
            ItemStack cast = mould.cast().copy();
            CustomData data = cast.get(DataComponents.CUSTOM_DATA);
            if (!BuiltInRegistries.ITEM.getKey(cast.getItem()).equals(ResourceLocation.parse("tconstruct:pick_head"))
                    || data == null || !data.copyTag().getString("Material").equals("tconstruct:copper")
                    || held.has(PotteryRegistry.MOLTEN.get())) {
                helper.fail("Pour did not produce a copper pick head and consume 180 mB: " + cast); return;
            }
            helper.runAfterDelay(450, () -> {   // 30 ticks for 180 mB to run in, then 400 to cool
                if (mould.hot()) { helper.fail("Casting did not cool"); return; }
                mould.open(player);
                boolean found = player.getInventory().items.stream().anyMatch(s -> ItemStack.isSameItemSameComponents(s, cast));
                if (!found) { helper.fail("Opening mould did not give the casting"); return; }
                helper.succeed();
            });
        });
    }

    /** Twin Cast (#2421): a crucible holding twice the mould's metal casts two pick heads in one pour. */
    @GameTest(template = "empty")
    public static void twinCastPoursTwoParts(GameTestHelper helper) {
        if (!ModList.get().isLoaded("tconstruct")) {
            helper.succeed(); // the pick head mould casts a Tinkers part; run with -PwithTinkers
            return;
        }
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, PotteryRegistry.PICK_HEAD_MOULD.get());
        MouldBlockEntity mould = (MouldBlockEntity) helper.getBlockEntity(at);
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.fromString("b0d1e000-0000-4000-8000-000000002421"), "twin_cast_test"));
        ExileXp.of(player).progress().restorePerk(MouldBlockEntity.TWIN_CAST);
        ItemStack held = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
        held.set(PotteryRegistry.MOLTEN.get(), new Molten(ResourceLocation.parse("tconstruct:molten_copper"), 360));
        mould.pour(player, held);
        helper.assertTrue(mould.cast().getCount() == 2, "Twin Cast should give two pick heads; got " + mould.cast());
        helper.assertTrue(!held.has(PotteryRegistry.MOLTEN.get()), "both castings' metal should be spent");
        helper.succeed();
    }
}
