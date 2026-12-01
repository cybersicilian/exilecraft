package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Invasions in a real server: a breacher's blocks, an invader's targets, and a whole invasion fought to victory. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InvasionGameTest {
    private static final String MUSTER = "exile_legends:hollowed_muster";

    private InvasionGameTest() {
    }

    @GameTest(template = "empty")
    public static void breachersBreakPlanksButNotStone(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1), feet = at.south(), head = feet.above();
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(feet, Blocks.OAK_PLANKS);
        helper.setBlock(head, Blocks.GLASS);
        Mob m = helper.spawn(EntityType.VINDICATOR, at);
        m.setNoAi(true);
        BlockPos center = helper.absolutePos(at.south(12));
        ServerLevel level = helper.getLevel();
        InvasionSpawner.breach(level, m, center);
        helper.assertBlockNotPresent(Blocks.OAK_PLANKS, feet);
        InvasionSpawner.breach(level, m, center);
        helper.assertBlockNotPresent(Blocks.GLASS, head);
        helper.setBlock(feet, Blocks.STONE);
        helper.setBlock(head, Blocks.COBBLESTONE);
        InvasionSpawner.breach(level, m, center);
        InvasionSpawner.breach(level, m, center);
        helper.assertBlockPresent(Blocks.STONE, feet);
        helper.assertBlockPresent(Blocks.COBBLESTONE, head);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void invadersAreTaggedKeptAndHuntTownsfolk(GameTestHelper helper) {
        UUID run = UUID.randomUUID();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Mob m = InvasionSpawner.spawn(helper.getLevel(), at,
                new InvasionDefinition.Group("minecraft:pillager", 1, 1, InvasionDefinition.Role.FIGHTER), run);
        if (m == null) throw new net.minecraft.gametest.framework.GameTestAssertException("a pillager should spawn");
        if (!run.equals(m.getPersistentData().getUUID(InvasionSpawner.TAG))) helper.fail("not tagged with its run");
        if (!m.isPersistenceRequired()) helper.fail("an invader should not despawn");
        boolean hunts = m.targetSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.getGoal() instanceof NearestAttackableTargetGoal<?>);
        if (!hunts) helper.fail("an invader should look for townspeople");
        Mob none = InvasionSpawner.spawn(helper.getLevel(), at,
                new InvasionDefinition.Group("minecraft:not_a_mob", 1, 1, InvasionDefinition.Role.FIGHTER), run);
        if (none != null) helper.fail("an unknown entity id should spawn nothing");
        m.discard();
        helper.succeed();
    }

    /** Found a town, begin the Hollowed Muster, cut every wave down as it comes; victory sets the flag. */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void aMusterFoughtToTheEndIsWon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(MUSTER);
        if (def.isEmpty()) throw new net.minecraft.gametest.framework.GameTestAssertException("the Hollowed Muster should load from data");
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        int radius = InvasionSpawner.MUSTER + 16;
        for (int dx = -radius; dx <= radius; dx += 16) {
            for (int dz = -radius; dz <= radius; dz += 16) {
                level.setChunkForced((center.getX() + dx) >> 4, (center.getZ() + dz) >> 4, true);
            }
        }
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, center, "Testwick");
        double safety = town.settlement.safety;
        InvasionData data = InvasionData.get(level.getServer());
        data.active = null;
        data.herald = null;
        Optional<Component> problem = InvasionManager.begin(level.getServer(), data, def.get(), town,
                ChronicleData.day(level.getServer()), 0.0);
        if (problem.isPresent()) throw new net.minecraft.gametest.framework.GameTestAssertException(problem.get().getString());
        UUID run = data.active.runId;
        int[] killed = {0};
        helper.onEachTick(() -> {
            if (data.active == null || !data.active.runId.equals(run)) return;
            for (UUID u : List.copyOf(data.active.alive.keySet())) {
                Entity e = level.getEntity(u);
                if (e instanceof LivingEntity l && l.isAlive()) {
                    l.kill();
                    killed[0]++;
                }
            }
        });
        helper.succeedWhen(() -> {
            if (!FoundryData.get(level.getServer()).hasFlag(def.get().victoryFlag())) {
                helper.fail("not won yet");
            }
            if (data.active != null) helper.fail("still under way");
            // A group whose mob isn't on the runtime sends nobody (the dev run lacks Iron's Artifice's illificers, #1004).
            int expected = 0;
            for (InvasionDefinition.Wave w : def.get().waves()) {
                for (InvasionDefinition.Group g : w.groups()) {
                    if (EntityType.byString(g.entity()).isPresent()) expected += g.count();
                }
            }
            if (killed[0] != expected) helper.fail("killed " + killed[0] + " invaders, the waves send " + expected);
            if (town.settlement.safety <= safety) helper.fail("victory should raise the town's safety");
            if (!data.lastEnded.containsKey(MUSTER)) helper.fail("the end day should be kept for the cooldown");
        });
    }

    /** #1240: from the water, a wave musters on the side with open water out there; by land, on the side it was sent. */
    @GameTest(template = "empty")
    public static void aMusterFromTheWaterRisesOnTheSeaSide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        for (int dx = -64; dx <= 64; dx += 16) {
            for (int dz = -64; dz <= 64; dz += 16) level.setChunkForced((center.getX() + dx) >> 4, (center.getZ() + dz) >> 4, true);
        }
        BlockPos east = InvasionSpawner.surface(level, center.east(InvasionSpawner.MUSTER));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) level.setBlockAndUpdate(east.offset(dx, -1, dz), Blocks.WATER.defaultBlockState());
        }
        double west = Math.PI;
        if (Math.abs(InvasionSpawner.waterSide(level, center, west).orElse(-1)) > 1e-6) helper.fail("the sea lies east");
        BlockPos at = InvasionSpawner.muster(level, center, west, true).orElseThrow();
        if (at.getX() <= center.getX()) helper.fail("a wave from the water should muster east, on the sea");
        BlockPos land = InvasionSpawner.muster(level, center, west, false).orElseThrow();
        if (land.getX() >= center.getX()) helper.fail("a wave by land comes from the side it was sent");
        helper.succeed();
    }
}
