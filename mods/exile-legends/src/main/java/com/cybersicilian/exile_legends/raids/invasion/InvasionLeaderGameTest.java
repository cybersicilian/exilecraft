package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Invasion leaders as barred minibosses (#1166), one test per leader's verb. A leader whose mod isn't on the dev
 * runtime is stood in for by a vanilla mob of its kind (a blaze for the Wildfire, a zombie for the Stackfed): the
 * framework is what is under test, not the other mod's mob.
 *
 * <p>{@link InvasionLeader} keeps one bar, one arena and one fed flag for the world (one invasion at a time), and each
 * test's {@code tick} and {@code clear()} reset them, so each leader test has a batch of its own and none runs beside
 * another (#1995). The bar and leash tests drop the roof ({@code skyAccess}): a leader set down at (1, 2, 1) stands in the
 * barrier ceiling of the one-block template otherwise.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InvasionLeaderGameTest {
    /** How far round the test the elder tests lay their floor: past the four blocks a leader is set down within. */
    private static final int FLOOR = 5;

    private InvasionLeaderGameTest() {
    }

    private static InvasionDefinition.Leader leader(String entity, String standIn, double health, InvasionDefinition.Verb verb,
                                                    double line) {
        String id = EntityType.byString(entity).isPresent() ? entity : standIn;
        return new InvasionDefinition.Leader(id, "The Test Leader", 0, health, 10, verb, line, Optional.empty());
    }

    private static Mob spawn(GameTestHelper helper, InvasionDefinition.Leader l, UUID run) {
        Mob m = InvasionLeader.spawn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)), l, run);
        if (m == null) throw new GameTestAssertException("the leader should spawn");
        return m;
    }

    /**
     * A stone floor at height 1 for {@code FLOOR} blocks round the test with open air over it, on ticking ground, then
     * {@code then} with the blocks that were there, which {@link #putBack} lays back, and last a roof: an enderman under
     * the day sky blinks away at random before it has lifted anything. The elder is set down on the surface
     * up to four blocks from the test, the template is one block of air walled in barriers, and the ground lies a block
     * under it: a chest at height 2 hung in the air out of the elder's reach ({@code ThiefGoal.TAKE}) without a floor.
     */
    private static void onAFloor(GameTestHelper helper, java.util.function.Consumer<java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState>> then) {
        Arena.whenLoaded(helper, new BlockPos(-FLOOR - 16, 0, -FLOOR - 16), new BlockPos(FLOOR + 16, 6, FLOOR + 16), () -> {
            ServerLevel level = helper.getLevel();
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.LinkedHashMap<>();
            for (BlockPos rel : BlockPos.betweenClosed(new BlockPos(-FLOOR, 1, -FLOOR), new BlockPos(FLOOR, 6, FLOOR))) {
                BlockPos p = helper.absolutePos(rel);
                was.put(p, level.getBlockState(p));
                level.setBlockAndUpdate(p, rel.getY() == 1 ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            // The elder weighs every store within sixteen blocks, other tests' leftovers too: empty those.
            BlockPos middle = helper.absolutePos(new BlockPos(1, 2, 1));
            int reach = FLOOR + 17;
            for (int cx = (middle.getX() - reach) >> 4; cx <= (middle.getX() + reach) >> 4; cx++) {
                for (int cz = (middle.getZ() - reach) >> 4; cz <= (middle.getZ() + reach) >> 4; cz++) {
                    net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) continue;
                    for (BlockPos p : new java.util.ArrayList<>(chunk.getBlockEntities().keySet())) {
                        if (chunk.getBlockEntity(p) instanceof net.minecraft.world.Container c) c.clearContent();
                    }
                }
            }
            then.accept(was);
            for (BlockPos rel : BlockPos.betweenClosed(new BlockPos(-FLOOR, 6, -FLOOR), new BlockPos(FLOOR, 6, FLOOR))) {
                level.setBlockAndUpdate(helper.absolutePos(rel), net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState());
            }
        });
    }

    private static void putBack(GameTestHelper helper, java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was) {
        was.forEach((p, state) -> {
            if (helper.getLevel().getBlockEntity(p) instanceof net.minecraft.world.Container c) c.clearContent();
            helper.getLevel().setBlockAndUpdate(p, state);
        });
    }

    /** An invasion under way with {@code m} as its leader, centred {@code away} blocks east of it. */
    private static InvasionData.Active active(Mob m, int away, BlockPos stack) {
        BlockPos c = m.blockPosition().east(away);
        InvasionData.Active a = new InvasionData.Active(UUID.randomUUID(), "exile_legends:test", UUID.randomUUID(),
                m.level().dimension().location().toString(), c.getX(), c.getY(), c.getZ(), 0, 0);
        a.targetX = stack.getX();
        a.targetY = stack.getY();
        a.targetZ = stack.getZ();
        a.leader = m.getUUID();
        return a;
    }

    /** The factor Core's role budget puts on what this mob deals (MobBudgets), 1 when it has none. */
    private static float budget(Mob m) {
        net.minecraft.nbt.CompoundTag tag = m.getPersistentData().getCompound(com.cybersicilian.exile_core.event.MobBudgets.TAG);
        return tag.isEmpty() || tag.getFloat("d") <= 0 ? 1F : tag.getFloat("d");
    }

    /** The Wildfire's verb is its own fight; ours is the bar, the health, the name and a player's grace after a big hit. */
    @GameTest(template = "empty", batch = "exile_legends_leader_bar", timeoutTicks = 120, skyAccess = true)
    public static void aLeaderCarriesItsBarAndGivesGraceAfterABigHit(GameTestHelper helper) {
        InvasionDefinition.Leader l = leader("friendsandfoes:wildfire", "minecraft:blaze", 2, InvasionDefinition.Verb.NONE, 0);
        Mob m = spawn(helper, l, UUID.randomUUID());
        m.setNoAi(true);
        float base = (float) m.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (Math.abs(m.getMaxHealth() - base * 2) > 0.01F) helper.fail("a leader's health should be raised x2");
        if (!InvasionLeader.leader(m) || m.getCustomName() == null) helper.fail("a leader is marked and named");
        ServerPlayer watcher = MockPlayers.join(helper, "leader_watcher");
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        InvasionData.Active a = active(m, 0, m.blockPosition());
        ServerLevel level = helper.getLevel();
        helper.onEachTick(() -> InvasionLeader.tick(level, a, l, List.of(watcher)));
        helper.runAfterDelay(11, () -> {
            if (!InvasionLeader.bar().map(b -> b.getPlayers().contains(watcher)).orElse(false)) {
                helper.fail("a watcher should see the leader's bar");
            }
            // A hit is big by what lands (a fifth of the player's health, AttackDirector.hitTaken), and by now the
            // leader's blows are scaled to its role's budget (MobBudgets, the tick after it joined): the blow is sized
            // so that four tenths land whatever that factor is. Before, 0.4 of health was thrown and less than a
            // fifth could land, so no grace began ("a player in grace takes no hit from the leader", 2026-12-14).
            float budget = budget(m);
            float before = p.getHealth();
            float thrown = p.getMaxHealth() * 0.4F / budget;
            p.hurt(level.damageSources().mobAttack(m), thrown);
            float after = p.getHealth();
            String blow = "threw " + thrown + ", landed " + (before - after) + " of " + p.getMaxHealth() + ", the leader's budget factor "
                    + budget + ", difficulty " + level.getDifficulty() + ", in grace "
                    + InvasionLeader.director(m).inGrace(p.getUUID(), level.getGameTime());
            if (after >= before) helper.fail("the big hit should land (" + blow + ")");
            if (before - after < p.getMaxHealth() * 0.2F) helper.fail("the big hit should land as a fifth of the player's health (" + blow + ")");
            p.invulnerableTime = 0;
            p.hurt(level.damageSources().mobAttack(m), 2F);
            if (p.getHealth() != after) helper.fail("a player in grace takes no hit from the leader (" + blow + ", then lost "
                    + (after - p.getHealth()) + ")");
        });
        helper.runAfterDelay(60, () -> {
            float before = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(level.damageSources().mobAttack(m), 2F);
            if (p.getHealth() >= before) helper.fail("grace ends after two seconds");
            m.discard();
            InvasionLeader.clear();
            MockPlayers.leave(watcher);
            helper.succeed();
        });
    }

    /** BossArena's leash: a leader pulled past it drops its target, heads home and heals. */
    @GameTest(template = "empty", batch = "exile_legends_leader_leash", timeoutTicks = 100, skyAccess = true)
    public static void aLeaderPulledPastItsLeashWalksHomeAndHeals(GameTestHelper helper) {
        InvasionDefinition.Leader l = leader("friendsandfoes:wildfire", "minecraft:blaze", 1, InvasionDefinition.Verb.NONE, 0);
        Mob m = spawn(helper, l, UUID.randomUUID());
        m.setHealth(m.getMaxHealth() / 2);
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        m.setTarget(p);
        // Its share of health, not the number: the tick after it joins, the leader is set to its role's budget
        // (MobBudgets) and keeps its share of a different maximum, and party scaling does the same once a second. A
        // budget that lowered the maximum left it below the number taken here for good ("walking home, it heals",
        // 2026-12-14). One heal on the way home is a hundredth of the maximum; half of one is asked for.
        float hurt = m.getHealth() / m.getMaxHealth();
        InvasionData.Active a = active(m, (int) InvasionPlan.LEADER_LEASH + 20, m.blockPosition());
        ServerLevel level = helper.getLevel();
        helper.onEachTick(() -> InvasionLeader.tick(level, a, l, List.of()));
        helper.succeedWhen(() -> {
            if (m.getTarget() != null) helper.fail("past the leash it drops its target");
            if (m.getHealth() / m.getMaxHealth() < hurt + 0.005F) {
                helper.fail("walking home, it heals (its share of health was " + hurt + " and is " + m.getHealth() / m.getMaxHealth()
                        + ": " + m.getHealth() + " of " + m.getMaxHealth() + ", lived " + m.tickCount + " ticks, its budget factor "
                        + budget(m) + ", in water or rain " + m.isInWaterRainOrBubble() + ", " + Math.sqrt(m.distanceToSqr(
                                net.minecraft.world.phys.Vec3.atBottomCenterOf(new BlockPos(a.centerX, a.centerY, a.centerZ))))
                        + " blocks from the centre, leash " + InvasionPlan.LEADER_LEASH + ")");
            }
            m.discard();
            InvasionLeader.clear();
        });
    }

    /** Smog Night's verb: half damage while its stack's air is over the line; cleaned, it takes it all. */
    @GameTest(template = "empty", batch = "exile_legends_leader_stackfed", timeoutTicks = 120)
    public static void theStackfedTakesHalfWhileItsStackSmokes(GameTestHelper helper) {
        InvasionDefinition.Leader l = leader("minetorio:behemoth_biter", "minecraft:zombie", 3, InvasionDefinition.Verb.STACK_FED, 0.25);
        Mob m = spawn(helper, l, UUID.randomUUID());
        m.setNoAi(true);
        ServerLevel level = helper.getLevel();
        BlockPos stack = helper.absolutePos(new BlockPos(3, 2, 3));
        ExileServices.pollution().addAir(level, stack, 1.0E6);
        InvasionData.Active a = active(m, 0, stack);
        helper.onEachTick(() -> InvasionLeader.tick(level, a, l, List.of()));
        helper.runAfterDelay(25, () -> {
            if (!InvasionLeader.fed()) helper.fail("a smoking stack feeds it");
            float before = m.getHealth();
            m.invulnerableTime = 0;
            m.hurt(level.damageSources().generic(), 8F);
            if (Math.abs(before - m.getHealth() - 4F) > 0.01F) helper.fail("fed, it takes half: " + (before - m.getHealth()));
            ExileServices.pollution().addAir(level, stack, -2.0E6);
        });
        helper.runAfterDelay(55, () -> {
            if (InvasionLeader.fed()) helper.fail("a cleaned stack starves it");
            float before = m.getHealth();
            m.invulnerableTime = 0;
            m.hurt(level.damageSources().generic(), 8F);
            if (Math.abs(before - m.getHealth() - 8F) > 0.01F) helper.fail("starved, it takes the whole hit");
            m.discard();
            InvasionLeader.clear();
            helper.succeed();
        });
    }

    /**
     * The Gleaning elder's verb: a thief that lifts a stack can't blink while it holds it, so it can be caught. An
     * enderman stands in for Enderman Overhaul's End enderman.
     */
    @GameTest(template = "empty", batch = "exile_legends_leader_blink", timeoutTicks = 200)
    public static void theElderCannotBlinkWhileItCarriesTheStack(GameTestHelper helper) {
        onAFloor(helper, was -> {
            InvasionDefinition.Leader l = leader("endermanoverhaul:end_enderman", "minecraft:enderman", 3, InvasionDefinition.Verb.BLINK, 0);
            Mob m = spawn(helper, l, UUID.randomUUID());
            BlockPos chest = new BlockPos(2, 2, 1);
            helper.setBlock(chest, net.minecraft.world.level.block.Blocks.CHEST);
            if (!(helper.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box)) {
                throw new GameTestAssertException("the chest should stand");
            }
            box.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 32));
            com.cybersicilian.exile_legends.raids.roles.RaiderRoles.give(m, com.cybersicilian.exile.rules.defence.RaidRole.THIEF,
                    null, helper.absolutePos(chest));
            helper.succeedWhen(() -> {
                if (!com.cybersicilian.exile_legends.raids.roles.RaiderRoles.carrying(m)) helper.fail("the elder should lift the stack");
                if (!net.neoforged.neoforge.event.EventHooks.onEnderTeleport(m, m.getX() + 8, m.getY(), m.getZ()).isCanceled()) {
                    helper.fail("holding the stack, it can't blink");
                }
                m.discard();
                InvasionLeader.clear();
                putBack(helper, was);
            });
        });
    }

    /**
     * The Gleaning elder goes for the stores' best stack (#2994): of two stores in reach it passes the nearer, holding
     * a small stack, for the one with the biggest, and lifts that whole. An enderman stands in for the End enderman.
     */
    @GameTest(template = "empty", batch = "exile_legends_leader_greed", timeoutTicks = 200, skyAccess = true)
    public static void theElderGoesForTheBiggestStack(GameTestHelper helper) {
        onAFloor(helper, was -> {
            InvasionDefinition.Leader l = leader("endermanoverhaul:end_enderman", "minecraft:enderman", 3, InvasionDefinition.Verb.BLINK, 0);
            Mob m = spawn(helper, l, UUID.randomUUID());
            BlockPos small = new BlockPos(2, 2, 1);
            BlockPos big = new BlockPos(1, 2, 3);
            for (BlockPos p : List.of(small, big)) helper.setBlock(p, net.minecraft.world.level.block.Blocks.CHEST);
            if (!(helper.getBlockEntity(small) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity near)
                    || !(helper.getBlockEntity(big) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity far)) {
                throw new GameTestAssertException("both chests should stand");
            }
            near.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 8));
            far.setItem(4, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 48));
            com.cybersicilian.exile_legends.raids.roles.RaiderRoles.give(m, com.cybersicilian.exile.rules.defence.RaidRole.THIEF,
                    null, helper.absolutePos(small));
            helper.succeedWhen(() -> {
                if (!com.cybersicilian.exile_legends.raids.roles.RaiderRoles.carrying(m)) helper.fail("the elder should lift a stack");
                net.minecraft.world.item.ItemStack held = m.getMainHandItem();
                if (!held.is(net.minecraft.world.item.Items.GOLD_INGOT) || held.getCount() != 48) {
                    helper.fail("it should carry the biggest stack (48 gold), not " + held);
                }
                if (near.getItem(0).getCount() != 8) helper.fail("the small stack stays where it was");
                m.discard();
                InvasionLeader.clear();
                putBack(helper, was);
            });
        });
    }

    /** The Eclipse leader's verb: in a Starfall crater it takes that crater's trick, the same crater the same trick. */
    @GameTest(template = "empty", batch = "exile_legends_leader_crater", timeoutTicks = 40)
    public static void theEclipseLeaderTakesItsCratersTrick(GameTestHelper helper) {
        InvasionDefinition.Leader l = leader("minecraft:ravager", "minecraft:zombie", 2, InvasionDefinition.Verb.CRATER, 0);
        Mob m = spawn(helper, l, UUID.randomUUID());
        m.setNoAi(true);
        ServerLevel level = helper.getLevel();
        com.cybersicilian.exile_core.variant.VariantRules.Rule starborn = com.cybersicilian.exile_core.variant.VariantRules.INSTANCE
                .named("starborn").orElseThrow(() -> new GameTestAssertException("the starborn rule should load from data"));
        com.cybersicilian.exile_core.variant.MobTraits.apply(m, starborn, List.of(starborn.traits().get(0)));
        List<com.cybersicilian.exile_core.variant.Variants.Trait> table = starborn.traits();
        for (long crater : new long[]{11L, 4242L, 99999L}) {
            InvasionLeader.trick(level, m, crater);
            var want = List.of(table.get(InvasionPlan.craterTrick(table.size(), crater)));
            if (!com.cybersicilian.exile_core.variant.MobTraits.traits(m).equals(want)) {
                helper.fail("crater " + crater + " should give " + want + ", not " + com.cybersicilian.exile_core.variant.MobTraits.traits(m));
            }
        }
        if (!com.cybersicilian.exile_core.variant.MobTraits.variant(m).equals(java.util.Optional.of("starborn"))) {
            helper.fail("it stays Starborn through its tricks");
        }
        m.discard();
        InvasionLeader.clear();
        helper.succeed();
    }
}
