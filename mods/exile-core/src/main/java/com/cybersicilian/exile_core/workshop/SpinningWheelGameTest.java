package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.work.HeldPieceBlockEntity;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The spinning wheel by strokes (#3571): a wool takes {@link SpinningWheelBlock#STROKES} plain ones and gives its string
 * once, bare hands finish what is on the distaff, a broken wheel gives its wool back, and a machine still spins a wool a use.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpinningWheelGameTest {
    private static final BlockPos AT = new BlockPos(3, 2, 3);

    private SpinningWheelGameTest() {}

    @GameTest(template = "room7")
    public static void aWoolTakesItsStrokes(GameTestHelper helper) {
        helper.setBlock(AT, Workshops.SPINNING_WHEEL.get());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = Worker.mob(helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(1, 2, 1)), skill -> 1, s -> {
            got.add(s.copy());
            return ItemStack.EMPTY;
        });
        helper.assertTrue(!SpinningWheelBlock.spin(level, pos, ItemStack.EMPTY, who), "a bare wheel spins nothing");
        ItemStack wool = new ItemStack(Items.RED_WOOL, 2);
        helper.assertTrue(SpinningWheelBlock.spin(level, pos, wool, who), "the first stroke");
        helper.assertTrue(wool.getCount() == 1, "one wool went on the distaff");
        for (int i = 1; i < SpinningWheelBlock.STROKES; i++) {
            helper.assertTrue(got.isEmpty(), "no string before stroke " + SpinningWheelBlock.STROKES);
            helper.assertTrue(SpinningWheelBlock.spin(level, pos, ItemStack.EMPTY, who), "stroke " + i + " with bare hands");
        }
        helper.assertTrue(got.size() == 1 && got.getFirst().is(Items.STRING) && got.getFirst().getCount() == SpinningWheelBlock.STRING, "its string, once");
        HeldPieceBlockEntity wheel = (HeldPieceBlockEntity) helper.getBlockEntity(AT);
        helper.assertTrue(wheel.piece().isEmpty() && wheel.parts().target(SpinningWheelBlock.YARN) == 0, "the distaff and the bobbin are bare again");
        SpinningWheelBlock.spin(level, pos, wool, who);
        level.destroyBlock(pos, false);
        helper.assertItemEntityPresent(Items.RED_WOOL, AT, 2);
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void aMachineSpinsAWoolAUse(GameTestHelper helper) {
        helper.setBlock(AT, Workshops.SPINNING_WHEEL.get());
        FakePlayer arm = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "spinner"));
        ItemStack wool = new ItemStack(Items.WHITE_WOOL, 2);
        SpinningWheelBlock.spin(helper.getLevel(), helper.absolutePos(AT), wool, Worker.of(arm));
        helper.assertTrue(wool.getCount() == 1, "one wool used");
        helper.assertTrue(arm.getInventory().countItem(Items.STRING) == SpinningWheelBlock.STRING, "its string at once");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void surplusCannotQueueAnotherPiece(GameTestHelper helper) {
        helper.setBlock(AT, Workshops.SPINNING_WHEEL.get());
        HeldPieceBlockEntity wheel = (HeldPieceBlockEntity) helper.getBlockEntity(AT);
        List<ItemStack> got = new ArrayList<>();
        Worker who = Worker.mob(helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(1, 2, 1)), skill -> 1, s -> {
            got.add(s.copy());
            return ItemStack.EMPTY;
        });
        ItemStack wool = new ItemStack(Items.WHITE_WOOL, 2);
        wheel.put(new ItemStack(Items.WHITE_WOOL));
        wheel.work(12); // Also covers a wheel saved with the old excessive carry.
        SpinningWheelBlock.spin(helper.getLevel(), helper.absolutePos(AT), wool, who);
        helper.assertTrue(got.size() == 1 && wool.getCount() == 1, "one result and one replacement wool");
        // The network stores part targets as a fraction of 254. Three quarters is between two ticks.
        float wound = new PartState(1).rest(0, 0.75f).target(0);
        helper.assertTrue(wheel.worked() == 3 && wheel.parts().target(SpinningWheelBlock.YARN) == wound,
                "surplus is capped one stroke short and the bobbin shows three quarters");
        SpinningWheelBlock.spin(helper.getLevel(), helper.absolutePos(AT), ItemStack.EMPTY, who);
        helper.assertTrue(got.size() == 2 && wheel.piece().isEmpty(), "empty hand finishes the loaded wool without spending another");
        SpinningWheelBlock.spin(helper.getLevel(), helper.absolutePos(AT), wool, who);
        helper.assertTrue(wool.isEmpty() && wheel.worked() == 1, "last wool is spent once and stays on the wheel");
        helper.succeed();
    }
}
