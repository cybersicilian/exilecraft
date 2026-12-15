package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.RaidDirector;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.Trick;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Raider roles on any mob (#1906): a climber tops a lipless wall and hangs under a lipped one; a sapper digs through an
 * earth wall and stops at stone bricks on a deep footing; a thief lifts a stack and drops it when killed; a band's
 * climber gets the same goal. Each raider is a husk (it doesn't burn by day), penned in a 3 by 3 yard with its target
 * twelve blocks east, so its only way out is its role's.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoleGameTest {
    /** The pen's east wall stands at x 4; a raider past this x is out. */
    static final double OUT = 5;

    private RoleGameTest() {
    }

    /** A floor at y 1 from x 0 to 12, and a pen round x 1 to 3, z 1 to 3: walls {@code high} tall, the east one of {@code east}. */
    private static void pen(GameTestHelper h, int high, Block wall, Block east, Block floor) {
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 1, z), x <= 4 ? floor : Blocks.STONE);
        }
        for (int y = 2; y < 2 + high; y++) {
            for (int i = 0; i <= 4; i++) {
                h.setBlock(new BlockPos(0, y, i), wall);
                h.setBlock(new BlockPos(i, y, 0), wall);
                h.setBlock(new BlockPos(i, y, 4), wall);
                h.setBlock(new BlockPos(4, y, i), i == 0 || i == 4 ? wall : east);
            }
        }
    }

    private static Mob raider(GameTestHelper h, RaidRole role) {
        Mob m = h.spawn(EntityType.HUSK, new BlockPos(2, 2, 2));
        RaiderRoles.give(m, role, null, h.absolutePos(new BlockPos(12, 2, 2)));
        return m;
    }

    private static boolean out(GameTestHelper h, Mob m) {
        return m.getX() > h.absolutePos(new BlockPos(0, 0, 0)).getX() + OUT;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimberTopsALiplessWall(GameTestHelper h) {
        pen(h, 4, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE);
        Mob m = raider(h, RaidRole.CLIMBER);
        h.succeedWhen(() -> h.assertTrue(out(h, m), "the climber should be over the four-high wall"));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLipStopsAClimber(GameTestHelper h) {
        pen(h, 4, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE);
        // A lip round the top of the yard's inner face: every cell by a wall, at the wall's top course.
        for (int x = 1; x <= 3; x++) {
            for (int z = 1; z <= 3; z++) if (x != 2 || z != 2) h.setBlock(new BlockPos(x, 5, z), Blocks.STONE_BRICKS);
        }
        Mob m = raider(h, RaidRole.CLIMBER);
        h.runAtTickTime(300, () -> {
            h.assertFalse(out(h, m), "a lip should hold the climber");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSapperDigsThroughEarth(GameTestHelper h) {
        pen(h, 3, Blocks.STONE_BRICKS, Blocks.DIRT, Blocks.STONE);
        Mob m = raider(h, RaidRole.SAPPER);
        h.succeedWhen(() -> h.assertTrue(out(h, m), "the sapper should be through the earth wall"));
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aDeepFootingStopsASapper(GameTestHelper h) {
        pen(h, 3, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.DIRT);
        // Earth under the yard to dig down in; under the east wall, three courses of stone bricks, then earth again.
        for (int x = 1; x <= 4; x++) {
            for (int z = 1; z <= 3; z++) {
                for (int y = -3; y <= 1; y++) {
                    boolean footing = x == 4 && y >= -1;
                    h.setBlock(new BlockPos(x, y, z), footing ? Blocks.STONE_BRICKS : Blocks.DIRT);
                }
            }
        }
        Mob m = raider(h, RaidRole.SAPPER);
        h.runAtTickTime(600, () -> {
            h.assertFalse(out(h, m), "three courses of stone bricks under the wall should stop the sapper");
            h.succeed();
        });
    }

    /**
     * The drop is looked for where the thief fell, by its true place in the level. The test asked for it at
     * {@code h.relativePos(m.blockPosition())}, and for a test that is not rotated the helper turns that offset half
     * round: the thief fell at (2, 2, 2), beside the chest, and the stack was looked for round (-2, 2, -2), five blocks
     * off ("Expected Iron Ingot item at ... (relative: -2,2,-2)" in every run). Each step keeps the first failure, since
     * a failed step fails the test but the sequence runs on and the last message thrown is the one reported.
     */
    @GameTest(template = "empty", timeoutTicks = 400, skyAccess = true)
    public static void aThiefDropsWhatItTookWhenKilled(GameTestHelper h) {
        for (int x = 0; x <= 6; x++) {
            for (int z = 0; z <= 4; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 2, z), Blocks.AIR); // the template's barrier walls (x 2, z 2) stand in the way (#1995)
            }
        }
        BlockPos chest = new BlockPos(4, 2, 2);
        h.setBlock(chest, Blocks.CHEST);
        ChestBlockEntity box = h.getBlockEntity(chest);
        box.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
        Mob m = h.spawn(EntityType.HUSK, new BlockPos(1, 2, 2));
        RaiderRoles.give(m, RaidRole.THIEF, null, h.absolutePos(new BlockPos(1, 2, -20)));
        String[] first = new String[1];
        BlockPos[] fell = new BlockPos[1]; // where it fell, in the level's own coordinates
        java.util.function.Supplier<String> state = () -> " ("
                + com.cybersicilian.exile_legends.raids.defence.DefenceAnswersGameTest.thief(h, m, chest, chest)
                + "; the chest holds " + box.getItem(0) + ")";
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(m.getMainHandItem().is(Items.IRON_INGOT) && m.getMainHandItem().getCount() == 16,
                        "the thief should hold the stack" + state.get()))
                .thenExecute(() -> {
                    try {
                        h.assertTrue(box.getItem(0).isEmpty(), "the stack should be gone from the chest" + state.get());
                        fell[0] = m.blockPosition();
                        m.kill();
                    } catch (net.minecraft.gametest.framework.GameTestAssertException e) {
                        first[0] = e.getMessage();
                        throw e;
                    }
                })
                .thenWaitUntil(() -> {
                    if (first[0] != null) throw new net.minecraft.gametest.framework.GameTestAssertException(first[0]);
                    java.util.List<net.minecraft.world.entity.item.ItemEntity> near = h.getLevel().getEntitiesOfClass(
                            net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(fell[0]).inflate(3));
                    h.assertTrue(near.stream().anyMatch(i -> i.getItem().is(Items.IRON_INGOT)),
                            "killed, the thief should drop the iron within 3 blocks of where it fell, "
                                    + com.cybersicilian.exile_legends.raids.defence.DefenceAnswersGameTest.offset(h, fell[0])
                                    + ": items there " + near.stream().map(i -> i.getItem().toString()).toList() + state.get());
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void aClimbersBandUsesTheSameGoal(GameTestHelper h) {
        h.assertTrue(RaidDirector.band(6, Trick.CLIMBERS).contains(RaidRole.CLIMBER), "a climbers band brings climbers");
        Mob m = RaidManager.spawnRaider(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)), RaidRole.CLIMBER, Trick.CLIMBERS,
                Optional.empty(), 0, null, h.absolutePos(new BlockPos(12, 2, 1)));
        h.assertTrue(m != null, "the band's climber should spawn");
        h.assertTrue(RaiderRoles.role(m).orElse(null) == RaidRole.CLIMBER, "it should carry the climber's role");
        h.assertTrue(m.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof ClimbGoal),
                "it should climb by the invasions' goal");
        m.discard();
        h.succeed();
    }
}
