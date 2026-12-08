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
        CrucibleBlockEntity crucible = (CrucibleBlockEntity) helper.getBlockEntity(pot);
        MouldBlockEntity mould = (MouldBlockEntity) helper.getBlockEntity(mouldPos);
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.fromString("b0d1e000-0000-4000-8000-000000002288"), "copper_test"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        ItemStack raw = new ItemStack(Items.RAW_COPPER, 2);
        crucible.addCharge(player, raw);
        if (!raw.isEmpty()) { helper.fail("Crucible did not accept two raw copper"); return; }
        helper.runAfterDelay(1210, () -> {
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
