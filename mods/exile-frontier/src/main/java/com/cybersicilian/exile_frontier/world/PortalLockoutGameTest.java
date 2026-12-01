package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.Below;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #9 playtest, headless: a valid obsidian frame, lit with fire, makes no Nether portal, and a deepslate-brick frame
 * struck with the Undergarden's Catalyst makes no Undergarden portal (#1573).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortalLockoutGameTest {
    /** Clear of the barrier the empty template leaves at (1, 2, 1). */
    private static final int Z = 4;
    private static final ResourceLocation UNDERGARDEN_PORTAL =
            ResourceLocation.fromNamespaceAndPath("undergarden", "undergarden_portal");

    private PortalLockoutGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void netherPortalFramesDoNotLight(GameTestHelper helper) {
        frame(helper, Blocks.OBSIDIAN);
        BlockPos inside = new BlockPos(1, 2, Z);
        PortalShape shape = new PortalShape(helper.getLevel(), helper.absolutePos(inside), Direction.Axis.X);
        helper.assertTrue(shape.isValid(), "the test frame is not a valid portal frame");
        helper.setBlock(inside, Blocks.FIRE);
        helper.runAtTickTime(5, () -> {
            for (int x = 1; x <= 2; x++) {
                for (int y = 2; y <= 4; y++) {
                    helper.assertBlockNotPresent(Blocks.NETHER_PORTAL, new BlockPos(x, y, Z));
                }
            }
            helper.succeed();
        });
    }

    /**
     * The Catalyst, used on a deepslate-brick frame the way a player uses it, lights nothing. Then the same Catalyst's
     * own {@code useOn}, called past the lockout, does light it, so the frame was one it would have lit. Without the
     * Undergarden in the run there is no Catalyst, and the Descent falls back to the Nether.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void undergardenCatalystNeverLights(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Optional<Item> catalyst = BuiltInRegistries.ITEM.getOptional(NetherPortalLockout.CATALYST);
        if (catalyst.isEmpty()) {
            helper.assertTrue(Below.dimension(level.getServer()) == Level.NETHER,
                    "no Undergarden in this run, yet the Descent doesn't fall back to the Nether");
            ExileFrontier.LOG.info("undergardenCatalystNeverLights: no Undergarden in this run, checked the fallback");
            helper.succeed();
            return;
        }
        helper.assertTrue(Below.dimension(level.getServer()) == Below.UNDERGARDEN,
                "the Undergarden is installed but the Descent doesn't land there");
        frame(helper, Blocks.DEEPSLATE_BRICKS); // in undergarden:portal_frame_blocks, the mod's and the pack's
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, Z - 2))),
                "catalyst_test");
        ItemStack stack = new ItemStack(catalyst.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos sill = helper.absolutePos(new BlockPos(1, 1, Z));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(sill).add(0, 0.5, 0), Direction.UP, sill, false);

        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(portalBlocks(helper) == 0, "the Catalyst lit an Undergarden portal");

        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(portalBlocks(helper) > 0,
                "the test frame is not one the Catalyst lights, so the check above proves nothing");
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 2, Z), new BlockPos(2, 4, Z))) {
            helper.setBlock(p, Blocks.AIR);
        }
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** A 4x5 frame along X with a 2x3 opening at x 1..2, y 2..4. */
    private static void frame(GameTestHelper helper, Block block) {
        for (int x = 0; x <= 3; x++) {
            helper.setBlock(new BlockPos(x, 1, Z), block);
            helper.setBlock(new BlockPos(x, 5, Z), block);
        }
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(0, y, Z), block);
            helper.setBlock(new BlockPos(3, y, Z), block);
        }
    }

    private static int portalBlocks(GameTestHelper helper) {
        int found = 0;
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 2, Z), new BlockPos(2, 4, Z))) {
            Block block = helper.getBlockState(p).getBlock();
            if (BuiltInRegistries.BLOCK.getKey(block).equals(UNDERGARDEN_PORTAL)) {
                found++;
            }
        }
        return found;
    }
}
