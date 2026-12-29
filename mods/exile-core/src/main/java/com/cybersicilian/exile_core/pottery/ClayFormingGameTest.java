package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.pottery.ClayPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Clay forming by hand (#2147, docs/diegetics-map.md § 6): pressing clay into every cell the form wants, layer by
 * layer, lifts the finished piece off the board and trains Construction; a pinch takes back the voxel just pressed.
 * The shape rules themselves are {@code ClayFormTest}'s; this drives the block the player's clicks drive.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ClayFormingGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    /** Passes over the 8 x 8 board; each pass presses at least one cell of the working layer. */
    private static final int MAX_PASSES = 64;

    private ClayFormingGameTest() {}

    private static ClayFormingBlockEntity laid(GameTestHelper h) {
        h.setBlock(AT, PotteryRegistry.CLAY_FORMING.get().defaultBlockState());
        ClayFormingBlockEntity be = (ClayFormingBlockEntity) h.getBlockEntity(AT);
        be.start();
        return be;
    }

    @GameTest(template = "empty", batch = "hand_work")
    public static void leavingAPieceBanksOnlyTheMissingClay(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "setter");
        try {
            var be = laid(h);
            var clay = new ItemStack(Items.CLAY_BALL, 64);
            var pattern = be.pattern();
            int first = Long.numberOfTrailingZeros(pattern.layer(0));
            be.add(p, clay, first % 8, first / 8);
            int placed = be.form().voxels();
            int due = pattern.balls(16) - be.form().ballsBack();
            int before = clay.getCount();
            h.assertTrue(placed > 0 && due >= 0, "Recipe needs a starting voxel");
            h.assertTrue(!be.pull(p, new ItemStack(Items.STONE), true), "Only clay pays for the work");
            h.assertTrue(be.pull(p, clay, true), "A partial piece can be left to set");
            h.assertTrue(be.form().voxels() == placed && clay.getCount() == before - due,
                    "Leaving the piece should only bank the missing clay");
            h.assertTrue(be.completePaid(null), "Work can finish with its owner offline");
            h.assertTrue(!be.completePaid(p), "A completed piece cannot pay twice");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "hand_work")
    public static void pressingEveryWantedCellFinishesThePiece(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "potter");
        try {
            ClayFormingBlockEntity be = laid(h);
            h.assertTrue(be.result() != null, "the forming board picked no form");
            Item piece = BuiltInRegistries.ITEM.get(be.result());
            ItemStack clay = new ItemStack(Items.CLAY_BALL, 64);
            long before = ExileXp.of(p).xp(Skill.CONSTRUCTION);
            // Only the cells the working layer wants: a voxel the pattern doesn't want is a mistake to pinch, and the
            // layer never matches while it stands (#2458).
            for (int pass = 0; pass < MAX_PASSES && !be.finished; pass++) {
                int y = be.form().workingLayer(be.pattern());
                for (int x = 0; x < ClayPattern.SIZE && !be.finished; x++)
                    for (int z = 0; z < ClayPattern.SIZE && !be.finished; z++)
                        if (be.pattern().get(x, y, z) && be.form().workingLayer(be.pattern()) == y) be.add(p, clay, x, z);
            }
            h.assertTrue(be.finished, "pressing every wanted cell never finished the piece");
            h.assertBlockPresent(Blocks.AIR, AT);
            h.assertItemEntityPresent(piece, AT, 2.0);
            h.assertTrue(clay.getCount() < 64, "the piece took no clay from the hand");
            h.assertTrue(ExileXp.of(p).xp(Skill.CONSTRUCTION) > before, "a formed piece paid no Construction XP");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "hand_work")
    public static void aPinchTakesBackThePressedVoxel(GameTestHelper h) {
        ServerPlayer p = MockPlayers.join(h, "pincher");
        try {
            ClayFormingBlockEntity be = laid(h);
            ItemStack clay = new ItemStack(Items.CLAY_BALL, 8);
            int x = -1, z = -1;
            for (int i = 0; i < ClayPattern.SIZE * ClayPattern.SIZE && x < 0; i++) {
                int cx = i % ClayPattern.SIZE, cz = i / ClayPattern.SIZE;
                be.add(p, clay, cx, cz);
                if (be.form().voxels() > 0) { x = cx; z = cz; }
            }
            h.assertTrue(x >= 0, "no cell of the board took clay");
            be.pinch(x, z);
            h.assertValueEqual(0, be.form().voxels(), "voxels left after pinching the only one pressed");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
