package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ordinary mobs scale with players near at spawn (#2476): a zombie spawned naturally beside one player keeps its
 * health and comes alone; beside four it has x1.75 health, and one or two more of its kind join it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PartyMobsGameTest {
    private PartyMobsGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void partyCountsFollowHitboxesAndSpectators(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        AABB bounds = new AABB(at);
        ServerPlayer p = MockPlayers.join(helper, "party_edge");
        try {
            for (double offset : new double[]{0.1, 0.5, 0.0}) {
                p.teleportTo(bounds.maxX + offset, bounds.minY, bounds.minZ + 0.5);
                checkCount(helper, bounds);
            }
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            checkCount(helper, bounds);
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    private static void checkCount(GameTestHelper helper, AABB bounds) {
        var level = helper.getLevel();
        int expected = level.getEntitiesOfClass(Player.class, bounds, p -> p.isAlive() && !p.isSpectator()).size();
        helper.assertTrue(PartyMobs.playersIn(level, bounds) == expected, "live party count matches player hitboxes");
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void fourPlayersMakeATougherBiggerPack(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        List<ServerPlayer> party = new ArrayList<>();
        try {
            for (int i = 0; i < 4; i++) {
                ServerPlayer p = MockPlayers.join(helper, "party" + i);
                p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                party.add(p);
            }
            for (int i = 1; i < 4; i++) party.get(i).setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            Zombie solo = EntityType.ZOMBIE.spawn(helper.getLevel(), at, MobSpawnType.NATURAL);
            helper.assertTrue(solo != null, "a zombie spawns");
            double base = solo.getMaxHealth();
            helper.assertTrue(solo.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                    .getModifier(PartyMobs.MODIFIER) == null, "alone (spectators don't count): no party health");
            for (int i = 1; i < 4; i++) party.get(i).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            AABB room = new AABB(at).inflate(8);
            int before = helper.getLevel().getEntitiesOfClass(Zombie.class, room).size();
            Zombie pack = EntityType.ZOMBIE.spawn(helper.getLevel(), at, MobSpawnType.NATURAL);
            helper.assertTrue(pack != null, "a second zombie spawns");
            double want = base * Scaling.partyMobHealth(4);
            helper.assertTrue(Math.abs(pack.getMaxHealth() - want) < 0.01, "four players near: x1.75 health, " + pack.getMaxHealth() + " of " + want);
            helper.assertTrue(pack.getHealth() == pack.getMaxHealth(), "it spawns at full health");
            helper.runAfterDelay(5, () -> {
                int joined = helper.getLevel().getEntitiesOfClass(Zombie.class, room).size() - before - 1;
                helper.assertTrue(joined >= 1 && joined <= 2, "one or two join the party's zombie: " + joined);
                helper.getLevel().getEntitiesOfClass(Zombie.class, room).forEach(Zombie::discard);
                party.forEach(MockPlayers::leave);
                helper.succeed();
            });
        } catch (RuntimeException e) {
            party.forEach(MockPlayers::leave);
            throw e;
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void elitesScaleByPartyTableFromOneToFourPlayers(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        List<ServerPlayer> party = new ArrayList<>();
        try {
            for (int i = 0; i < 4; i++) {
                ServerPlayer p = MockPlayers.join(helper, "elite_party_" + i);
                p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                party.add(p);
            }
            for (int i = 1; i < 4; i++) party.get(i).setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            Zombie solo = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(solo != null, "solo zombie creates");
            solo.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
            solo.getPersistentData().putString("apoth.miniboss", "test:elite");
            helper.getLevel().addFreshEntity(solo);
            double base = solo.getMaxHealth();
            helper.assertTrue(Math.abs(base - solo.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)) < 0.01,
                    "one player gives 1.0x elite factor");

            for (int i = 1; i < 4; i++) party.get(i).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            PartyScaling.scaleElite(solo, helper.getLevel());
            double want = base * PartyScaling.table().eliteFactor(4);
            helper.assertTrue(Math.abs(solo.getMaxHealth() - want) < 0.01,
                    "four players scale elite health to " + want + ", got " + solo.getMaxHealth());
            solo.discard();
            helper.succeed();
        } finally {
            party.forEach(MockPlayers::leave);
        }
    }
}
