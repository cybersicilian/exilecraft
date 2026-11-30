package com.cybersicilian.exile.compat.extinguish;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Snuffed twins and putting flames out, on vanilla's soul torch and soul campfire (the dev run has no other mods; the
 * same code serves every mod's blocks). The flameless-biome check itself needs the Aether's {@code #aether:ultracold},
 * so it is checked in the pack. {@code ./gradlew :exile-compat:runGameTestServer}.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ExtinguishGameTest {
    private static final BlockPos FLOOR = new BlockPos(1, 1, 1);
    private static final BlockPos SPOT = FLOOR.above();

    private ExtinguishGameTest() {}

    private static SnuffedBlock soulTorchTwin(GameTestHelper helper) {
        return Snuffed.twinOf(Blocks.SOUL_TORCH).orElseThrow(() -> new GameTestAssertException("no snuffed soul torch"));
    }

    @GameTest(template = "empty")
    public static void twinIsDarkAndDropsItsSource(GameTestHelper helper) {
        SnuffedBlock twin = soulTorchTwin(helper);
        helper.assertTrue(twin.defaultBlockState().getLightEmission() == 0, "a snuffed torch gives no light");
        helper.assertValueEqual(twin.getLootTable(), Blocks.SOUL_TORCH.getLootTable(), "drops");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void putOutKeepsAWallTorchFacing(GameTestHelper helper) {
        helper.setBlock(FLOOR.above().north(), Blocks.STONE);
        helper.setBlock(SPOT, Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH));
        Extinguishing.putOut(helper.getLevel(), helper.absolutePos(SPOT));
        BlockState out = helper.getBlockState(SPOT);
        helper.assertTrue(out.getBlock() instanceof SnuffedBlock, "the wall torch became its snuffed twin");
        helper.assertValueEqual(out.getValue(WallTorchBlock.FACING), Direction.SOUTH, "facing");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void putOutTurnsALitPropertyOff(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(SPOT, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        helper.assertValueEqual(Extinguishing.putOut(helper.getLevel(), helper.absolutePos(SPOT)),
                Extinguishing.Outcome.PUT_OUT, "outcome");
        helper.assertBlockProperty(SPOT, CampfireBlock.LIT, false);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void flintRelightsASnuffedTorchWhereFlamesBurn(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(SPOT, soulTorchTwin(helper).defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, flint);
        BlockPos abs = helper.absolutePos(SPOT);
        helper.getBlockState(SPOT).useItemOn(flint, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        helper.assertBlockPresent(Blocks.SOUL_TORCH, SPOT);
        helper.assertTrue(flint.getDamageValue() == 1, "the flint and steel wore");
        helper.succeed();
    }
}
