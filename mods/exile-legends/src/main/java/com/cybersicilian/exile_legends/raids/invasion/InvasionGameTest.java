package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.level.block.state.BlockState;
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
                new InvasionDefinition.Group("minecraft:pillager", 1, 1, RaidRole.FIGHTER), run);
        if (m == null) throw new net.minecraft.gametest.framework.GameTestAssertException("a pillager should spawn");
        if (!run.equals(m.getPersistentData().getUUID(InvasionSpawner.TAG))) helper.fail("not tagged with its run");
        if (!m.isPersistenceRequired()) helper.fail("an invader should not despawn");
        boolean hunts = m.targetSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.getGoal() instanceof NearestAttackableTargetGoal<?>);
        if (!hunts) helper.fail("an invader should look for townspeople");
        Mob none = InvasionSpawner.spawn(helper.getLevel(), at,
                new InvasionDefinition.Group("minecraft:not_a_mob", 1, 1, RaidRole.FIGHTER), run);
        if (none != null) helper.fail("an unknown entity id should spawn nothing");
        m.discard();
        helper.succeed();
    }

    /**
     * Sets the ground round {@code center} ticking out past the muster ring and runs {@code then} once all of it does:
     * a wave musters only on ticking ground, and the runner force-loads no more than the one-block template's own
     * chunks. What earlier tests left standing there is taken away first; each of these tests is alone in its batch.
     */
    private static void onTickingGround(GameTestHelper helper, int reach, Runnable then) {
        BlockPos center = new BlockPos(1, 2, 1);
        Arena.whenLoaded(helper, center.offset(-reach, -2, -reach), center.offset(reach, 2, reach), () -> {
            Arena.clear(helper, center, reach);
            then.run();
        });
    }

    /** Sets {@code state} at {@code p}, keeping what stood there for {@link #putBack}. */
    private static void put(ServerLevel level, Map<BlockPos, BlockState> was, BlockPos p, BlockState state) {
        was.putIfAbsent(p.immutable(), level.getBlockState(p));
        level.setBlockAndUpdate(p, state);
    }

    /**
     * Puts back what a sea test changed. The tests stand six blocks apart and nothing is cleared between batches, so
     * a sea or a boom left behind lies across the next sea test's shore: its landings are then all under water or
     * behind the last test's boom (the Wreckers' landings, 2026-12-14).
     */
    private static void putBack(ServerLevel level, Map<BlockPos, BlockState> was) {
        was.forEach(level::setBlockAndUpdate);
    }

    /** The sea: everything 20 or more blocks east of the centre, out past the muster ring. */
    private static void sea(ServerLevel level, Map<BlockPos, BlockState> was, BlockPos center) {
        for (int dx = 20; dx <= InvasionSpawner.MUSTER + 8; dx++) {
            for (int dz = -InvasionSpawner.MUSTER - 8; dz <= InvasionSpawner.MUSTER + 8; dz++) {
                BlockPos top = InvasionSpawner.surface(level, center.offset(dx, 0, dz));
                put(level, was, top.below(), Blocks.WATER.defaultBlockState());
            }
        }
    }

    /**
     * Found a town, begin the Hollowed Muster, cut every wave down as it comes; victory sets the flag. Alone in its
     * batch: there is one invasion at a time ({@link InvasionData#active}), and any other test that begins or clears
     * one while this runs ends it ("still under way", 2026-12-14). Each group comes scaled for the players watching the
     * town ({@link InvasionPlan#count}), and players other tests left logged in count.
     */
    @GameTest(template = "empty", batch = "exile_legends_muster_won", timeoutTicks = 1200)
    public static void aMusterFoughtToTheEndIsWon(GameTestHelper helper) {
        onTickingGround(helper, InvasionSpawner.MUSTER + 16, () -> musterWon(helper));
    }

    private static void musterWon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Optional<InvasionDefinition> def = InvasionDefinitions.INSTANCE.get(MUSTER);
        if (def.isEmpty()) throw new net.minecraft.gametest.framework.GameTestAssertException("the Hollowed Muster should load from data");
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, center, "Testwick");
        double safety = town.settlement.safety;
        InvasionData data = InvasionData.get(level.getServer());
        data.active = null;
        data.herald = null;
        data.records.remove(InvasionRecord.key(MUSTER, town.settlement.id));
        FoundryData.get(level.getServer()).clearFlag(def.get().victoryFlag());
        int players = Math.max(1, InvasionManager.watchers(level, center).size());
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
                    if (EntityType.byString(g.entity()).isPresent()) expected += InvasionPlan.count(g.count(), players);
                }
            }
            if (killed[0] != expected) {
                helper.fail("killed " + killed[0] + " invaders, the waves send " + expected + " with " + players + " watching");
            }
            if (town.settlement.safety <= safety) helper.fail("victory should raise the town's safety");
            if (!data.lastEnded.containsKey(MUSTER)) helper.fail("the end day should be kept for the cooldown");
            SettlementData.get(level.getServer()).forget(town.settlement.id);
        });
    }

    /** #1240: from the water, a wave musters on the side with open water out there; by land, on the side it was sent. */
    // Roofless: a roofed test's barrier ceiling is the top of every column it covers (#1985, #1995).
    @GameTest(template = "empty", batch = "exile_legends_sea_side", skyAccess = true)
    public static void aMusterFromTheWaterRisesOnTheSeaSide(GameTestHelper helper) {
        onTickingGround(helper, 64, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
            Map<BlockPos, BlockState> was = new LinkedHashMap<>();
            try {
                BlockPos east = InvasionSpawner.surface(level, center.east(InvasionSpawner.MUSTER));
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) put(level, was, east.offset(dx, -1, dz), Blocks.WATER.defaultBlockState());
                }
                double west = Math.PI;
                if (Math.abs(InvasionSpawner.waterSide(level, center, west).orElse(-1)) > 1e-6) helper.fail("the sea lies east");
                BlockPos at = InvasionSpawner.muster(level, center, west, true).orElseThrow();
                if (at.getX() <= center.getX()) helper.fail("a wave from the water should muster east, on the sea");
                BlockPos land = InvasionSpawner.muster(level, center, west, false).orElseThrow();
                if (land.getX() >= center.getX()) helper.fail("a wave by land comes from the side it was sent");
            } finally {
                putBack(level, was);
            }
            helper.succeed();
        });
    }

    /** #1172: the Wreckers' landers come ashore at many points along the shore, each on dry ground at the water's edge. */
    // Roofless: a roofed test's barrier ceiling is the top of every column it covers (#1985, #1995).
    @GameTest(template = "empty", batch = "exile_legends_wreckers_shore", skyAccess = true)
    public static void wreckersComeAshoreAlongTheWholeShore(GameTestHelper helper) {
        onTickingGround(helper, 64, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
            Map<BlockPos, BlockState> was = new LinkedHashMap<>();
            try {
                sea(level, was, center);
                List<BlockPos> landings = InvasionSpawner.landings(level, center);
                if (landings.stream().distinct().count() < 3) helper.fail("landers should come ashore at several points, got " + landings);
                for (BlockPos p : landings) {
                    if (p.getX() <= center.getX()) helper.fail("a landing on the land side: " + p);
                    if (!level.getFluidState(p.below()).isEmpty()) helper.fail("a landing in the water: " + p);
                    if (!level.getFluidState(InvasionSpawner.surface(level, p.east()).below()).is(net.minecraft.tags.FluidTags.WATER)) {
                        helper.fail("a landing away from the water's edge: " + p);
                    }
                }
            } finally {
                putBack(level, was);
            }
            helper.succeed();
        });
    }

    /**
     * #1295: a harbour boom (a line of waterlogged chains, {@code #exile_legends:harbour_booms}) across the water closes
     * every landing behind it; boom half the harbour and the Wreckers land only on the open half.
     */
    @GameTest(template = "empty", batch = "exile_legends_harbour_boom")
    public static void aBoomAcrossTheWaterClosesTheLandingsBehindIt(GameTestHelper helper) {
        onTickingGround(helper, 64, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
            Map<BlockPos, BlockState> was = new LinkedHashMap<>();
            try {
                sea(level, was, center);
                if (InvasionSpawner.landings(level, center).size() < 3) helper.fail("an open shore should have landings");
                BlockState chain = Blocks.CHAIN.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.ChainBlock.AXIS, net.minecraft.core.Direction.Axis.Z)
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true);
                // Half a boom: across the southern half of the harbour, 30 blocks out.
                for (int dz = 0; dz <= InvasionSpawner.MUSTER + 8; dz++) {
                    put(level, was, InvasionSpawner.surface(level, center.offset(30, 0, dz)).below(), chain);
                }
                List<BlockPos> half = InvasionSpawner.landings(level, center);
                if (half.isEmpty()) helper.fail("the northern half is still open");
                for (BlockPos p : half) if (p.getZ() >= center.getZ()) helper.fail("a landing behind the boom: " + p);
                for (int dz = -InvasionSpawner.MUSTER - 8; dz < 0; dz++) {
                    put(level, was, InvasionSpawner.surface(level, center.offset(30, 0, dz)).below(), chain);
                }
                List<BlockPos> none = InvasionSpawner.landings(level, center);
                if (!none.isEmpty()) helper.fail("a boom across the whole harbour should close every landing, got " + none);
            } finally {
                putBack(level, was);
            }
            helper.succeed();
        });
    }

    /** #1172, the Backlash's framework: the machine is found among block entities, cracks with blows and is lost with them. */
    @GameTest(template = "empty")
    public static void aTargetMachineCracksAndIsLost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.FURNACE);
        BlockPos machine = helper.absolutePos(new BlockPos(3, 2, 3));
        if (!TargetBlocks.find(level, center, "minecraft:furnace").equals(Optional.of(machine))) helper.fail("the furnace should be found");
        if (TargetBlocks.find(level, center, "minecraft:blast_furnace").isPresent()) helper.fail("nothing else should be");
        InvasionData.Active a = new InvasionData.Active(UUID.randomUUID(), "exile_legends:test", UUID.randomUUID(),
                level.dimension().location().toString(), center.getX(), center.getY(), center.getZ(), 0, 0);
        a.targetX = machine.getX();
        a.targetY = machine.getY();
        a.targetZ = machine.getZ();
        InvasionDefinition.TargetBlock t = new InvasionDefinition.TargetBlock("minecraft:furnace", 2);
        if (TargetBlocks.gone(level, a, t)) helper.fail("no blows yet");
        Mob z = helper.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 4));
        z.setNoAi(true);
        a.alive.put(z.getUUID(), new InvasionData.Member(1, 0, false, z.blockPosition().asLong()));
        if (TargetBlocks.gone(level, a, t)) helper.fail("one blow of two should only crack it");
        if (!TargetBlocks.gone(level, a, t)) helper.fail("the second blow should break it");
        helper.assertBlockNotPresent(Blocks.FURNACE, new BlockPos(3, 2, 3));
        a.targetHits = 0;
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.FURNACE);
        a.alive.clear();
        if (TargetBlocks.gone(level, a, t)) helper.fail("a standing machine with nobody at it holds");
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.AIR);
        if (!TargetBlocks.gone(level, a, t)) helper.fail("a machine broken by anyone loses the invasion");
        z.discard();
        helper.succeed();
    }

    /**
     * The Act 8 and Act 9 rosters load from data (#2287): the Eclipse always, the Engine Crews with Mobs of Mythology on
     * the runtime. An Eclipse invader comes Starborn, though invaders spawn as events the variant rules never touch.
     */
    @GameTest(template = "empty")
    public static void theEclipseAndTheEngineCrewsLoadAndTheEclipseComesStarborn(GameTestHelper helper) {
        Optional<InvasionDefinition> eclipse = InvasionDefinitions.INSTANCE.get("exile_legends:eclipse");
        if (eclipse.isEmpty()) throw new net.minecraft.gametest.framework.GameTestAssertException("the Eclipse should load from data");
        boolean myth = net.neoforged.fml.ModList.get().isLoaded("mobs_of_mythology");
        if (myth != InvasionDefinitions.INSTANCE.get("exile_legends:engine_crews").isPresent()) {
            helper.fail("the Engine Crews load exactly when Mobs of Mythology does");
        }
        Mob m = InvasionSpawner.spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)),
                new InvasionDefinition.Group("minecraft:vindicator", 1, 1, RaidRole.FIGHTER), UUID.randomUUID());
        if (m == null) throw new net.minecraft.gametest.framework.GameTestAssertException("a vindicator should spawn");
        InvasionSpawner.variant(helper.getLevel(), m, eclipse.get().variant());
        if (!com.cybersicilian.exile_core.variant.MobTraits.variant(m).equals(Optional.of("starborn"))) {
            helper.fail("an Eclipse invader comes Starborn");
        }
        if (com.cybersicilian.exile_core.variant.MobTraits.traits(m).size() != 1) helper.fail("one trick each");
        m.discard();
        helper.succeed();
    }
}
