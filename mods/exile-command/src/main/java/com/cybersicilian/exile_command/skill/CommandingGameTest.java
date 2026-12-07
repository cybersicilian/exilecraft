package com.cybersicilian.exile_command.skill;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.post.Battles;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Commanding's perks on units under a commander's orders (docs/progression/skills-niche-10.md). The commander is a
 * mock player in the player list, so a unit's order finds its giver as in play; each test takes them out again.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CommandingGameTest {
    private CommandingGameTest() {
    }

    private static ServerPlayer commander(GameTestHelper h, String... perks) {
        ServerPlayer p = MockPlayers.join(h, "commander");
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        return p;
    }

    private static void dismiss(GameTestHelper h, ServerPlayer p) {
        MockPlayers.leave(p);
    }

    @SuppressWarnings("unchecked")
    private static TownspersonEntity unit(GameTestHelper h, BlockPos at, ServerPlayer under) {
        TownspersonEntity t = h.spawn((EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(
                ResourceLocation.parse("exile_commons:townsperson")), at);
        if (under != null) t.setData(CommandRegistries.ORDER, Order.hold(t.blockPosition()).by(under.getUUID()));
        return t;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
    }

    /** Steady Ranks: a blow can't push a unit under the commander's orders; one with no order is pushed. */
    @GameTest(template = "field")
    public static void steadyRanksHoldTheirGround(GameTestHelper h) {
        floor(h);
        ServerPlayer p = commander(h, "commanding.steady_ranks");
        PathfinderMob held = unit(h, new BlockPos(2, 1, 2), p);
        PathfinderMob loose = unit(h, new BlockPos(6, 1, 2), null);
        held.knockback(1.0, 1, 0);
        loose.knockback(1.0, 1, 0);
        h.assertTrue(held.getDeltaMovement().horizontalDistanceSqr() < 1.0E-6, "a unit under orders stands its ground");
        h.assertTrue(loose.getDeltaMovement().horizontalDistanceSqr() > 0.01, "a unit with no order is knocked back");
        dismiss(h, p);
        h.succeed();
    }

    /** Not Today: a killing blow leaves the unit at one heart; a second within five minutes kills it. */
    @GameTest(template = "field")
    public static void notTodayLeavesOneHeartOnce(GameTestHelper h) {
        floor(h);
        ServerPlayer p = commander(h, "commanding.not_today");
        PathfinderMob u = unit(h, new BlockPos(3, 1, 3), p);
        u.hurt(h.getLevel().damageSources().generic(), 1000);
        h.assertTrue(u.isAlive() && u.getHealth() == Commanding.NOT_TODAY_HEALTH, "spared at one heart, got " + u.getHealth());
        u.invulnerableTime = 0;
        u.hurt(h.getLevel().damageSources().generic(), 1000);
        h.assertTrue(u.isDeadOrDying(), "only once every five minutes");
        dismiss(h, p);
        h.succeed();
    }

    /** Second Wind: a unit under orders that fells a hostile heals two hearts. */
    @GameTest(template = "field")
    public static void secondWindHealsTheVictor(GameTestHelper h) {
        floor(h);
        ServerPlayer p = commander(h, "commanding.second_wind");
        PathfinderMob u = unit(h, new BlockPos(2, 1, 2), p);
        u.setHealth(5);
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(4, 1, 2));
        z.hurt(h.getLevel().damageSources().mobAttack(u), 1000);
        h.assertTrue(z.isDeadOrDying(), "the zombie falls");
        h.assertTrue(u.getHealth() == 5 + Commanding.SECOND_WIND, "the victor heals two hearts, got " + u.getHealth());
        dismiss(h, p);
        h.succeed();
    }

    /** Rally Cry: a guard near the bell is stirred, and so is a unit under the ringer's orders; a civilian isn't. */
    @GameTest(template = "field")
    public static void rallyCryStirsGuardsAndTheRingersUnits(GameTestHelper h) {
        floor(h);
        ServerPlayer p = commander(h);
        TownspersonEntity guard = unit(h, new BlockPos(2, 1, 2), null);
        Roles.set(guard, RoleKind.GUARD);
        TownspersonEntity mine = unit(h, new BlockPos(4, 1, 2), p);
        Roles.set(mine, RoleKind.CIVILIAN);
        TownspersonEntity idle = unit(h, new BlockPos(6, 1, 2), null);
        Roles.set(idle, RoleKind.CIVILIAN);
        Commanding.rally(h.getLevel(), h.absolutePos(new BlockPos(4, 1, 4)), p);
        h.assertTrue(guard.hasEffect(MobEffects.DAMAGE_BOOST), "the guard hits harder");
        h.assertTrue(mine.hasEffect(MobEffects.MOVEMENT_SPEED), "the ringer's unit moves faster");
        h.assertFalse(idle.hasEffect(MobEffects.DAMAGE_BOOST), "a civilian under no one's orders stays as they are");
        dismiss(h, p);
        h.succeed();
    }

    /** A battle in which a hostile fell trains the commander at the town's post when it ends; a bell rung for nothing doesn't. */
    @GameTest(template = "field")
    public static void aBattleSeenOutTrainsTheCommanderAtThePost(GameTestHelper h) {
        floor(h);
        ServerPlayer p = commander(h);
        BlockPos post = h.absolutePos(new BlockPos(1, 1, 1));
        Sessions.track(p.getUUID(), h.getLevel().dimension(), post, 64);
        UUID town = Alarms.town(h.getLevel(), post);
        Skill commanding = Skill.require("commanding");
        Alarms.set(h.getLevel(), town, Alarm.State.BATTLE);
        Alarms.set(h.getLevel(), town, Alarm.State.PEACE);
        h.assertTrue(ExileXp.of(p).progress().xp(commanding) == 0, "a battle where nothing fell trains no one");
        Alarms.set(h.getLevel(), town, Alarm.State.BATTLE);
        h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3)).kill();
        h.assertTrue(Battles.report(h.getLevel(), town).filter(r -> r.running() && r.byWorks() == 1).isPresent(),
                "the battle report counts the zombie as it falls");
        Alarms.set(h.getLevel(), town, Alarm.State.ALERT);
        h.assertTrue(ExileXp.of(p).progress().xp(commanding) > 0, "the commander who saw it out trains");
        h.assertTrue(Battles.report(h.getLevel(), town).filter(r -> !r.running() && r.felled() == 1).isPresent(),
                "the town keeps the last battle's report");
        Sessions.forget(p.getUUID());
        dismiss(h, p);
        h.succeed();
    }
}
