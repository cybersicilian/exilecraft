package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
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
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InvasionLeaderGameTest {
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

    /** The Wildfire's verb is its own fight; ours is the bar, the health, the name and a player's grace after a big hit. */
    @GameTest(template = "empty", timeoutTicks = 120)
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
            p.hurt(level.damageSources().mobAttack(m), p.getMaxHealth() * 0.4F);
            float after = p.getHealth();
            if (after >= p.getMaxHealth()) helper.fail("the big hit should land");
            p.invulnerableTime = 0;
            p.hurt(level.damageSources().mobAttack(m), 2F);
            if (p.getHealth() != after) helper.fail("a player in grace takes no hit from the leader");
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
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLeaderPulledPastItsLeashWalksHomeAndHeals(GameTestHelper helper) {
        InvasionDefinition.Leader l = leader("friendsandfoes:wildfire", "minecraft:blaze", 1, InvasionDefinition.Verb.NONE, 0);
        Mob m = spawn(helper, l, UUID.randomUUID());
        m.setHealth(m.getMaxHealth() / 2);
        Player p = helper.makeMockPlayer(GameType.SURVIVAL);
        m.setTarget(p);
        float hurt = m.getHealth();
        InvasionData.Active a = active(m, (int) InvasionPlan.LEADER_LEASH + 20, m.blockPosition());
        ServerLevel level = helper.getLevel();
        helper.onEachTick(() -> InvasionLeader.tick(level, a, l, List.of()));
        helper.succeedWhen(() -> {
            if (m.getTarget() != null) helper.fail("past the leash it drops its target");
            if (m.getHealth() <= hurt) helper.fail("walking home, it heals");
            m.discard();
            InvasionLeader.clear();
        });
    }

    /** Smog Night's verb: half damage while its stack's air is over the line; cleaned, it takes it all. */
    @GameTest(template = "empty", timeoutTicks = 120)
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
}
