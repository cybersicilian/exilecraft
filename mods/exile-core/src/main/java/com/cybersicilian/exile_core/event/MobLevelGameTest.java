package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.LevelBands.Band;
import com.cybersicilian.exile.rules.LevelBands.Scope;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Monster levels from bands (#671): the place names the level before the creature does (#2474), the overworld by its
 * rings, and the level moves the XP gap.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MobLevelGameTest {
    private MobLevelGameTest() {}

    @GameTest(template = "empty")
    public static void aBandSetsTheLevelAndTheGap(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Zombie banded = EntityType.ZOMBIE.spawn(helper.getLevel(), pos, MobSpawnType.SPAWNER);
        Zombie plain = EntityType.ZOMBIE.spawn(helper.getLevel(), pos, MobSpawnType.SPAWNER);
        helper.assertTrue(banded != null && plain != null, "zombies spawn");
        List<Band> bands = List.of(
                new Band(Scope.DIMENSION, "minecraft:overworld", 1, 5),
                new Band(Scope.ENTITY, "minecraft:zombie", 45, 55));
        Band band = MobLevelTable.bandFor(bands, banded, helper.getLevel(), pos).orElse(null);
        helper.assertTrue(band != null && band.min() == 1, "the place comes before the creature (#2474): " + band);
        helper.assertTrue(MobLevelTable.bandFor(List.of(bands.get(1)), banded, helper.getLevel(), pos).map(Band::min).orElse(0) == 45,
                "where no place has a band the creature's applies");

        ServerPlayer player = MockPlayers.join(helper, "leveller");
        try {
            banded.getPersistentData().putInt(MobLevels.TAG, 500);
            plain.getPersistentData().remove(MobLevels.TAG);
            int skill = ExileXp.of(player).level(Skill.ARCHERY);
            helper.assertTrue(MobLevels.of(banded, player, Skill.ARCHERY) == 500, "the tag is the level");
            boolean plainUnbanded = MobLevelTable.INSTANCE.bandFor(plain, helper.getLevel(), pos).isEmpty();
            if (plainUnbanded) {
                helper.assertTrue(MobLevels.of(plain, player, Skill.ARCHERY) == com.cybersicilian.exile.rules.Scaling.levelOfSkill(skill), "an unbanded creature counts as your level");
            }
            double gap = SkillRules.levelGapFactor(MobLevels.of(banded, player, Skill.ARCHERY), skill);
            helper.assertTrue(gap > 1, "a level 500 monster pays more XP than one at your level: x" + gap);
            banded.discard();
            plain.discard();
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    /** The same zombie in two rings reads two levels (#2474): the ring lookup is swapped for one split at x = 0. */
    @GameTest(template = "empty")
    public static void twoRingsTwoLevels(GameTestHelper helper) {
        var before = ExileServices.ringLookup();
        BlockPos west = helper.absolutePos(new BlockPos(0, 1, 1)), east = helper.absolutePos(new BlockPos(2, 1, 1));
        int split = helper.absolutePos(new BlockPos(1, 1, 1)).getX();
        ExileServices.installRings((level, at) -> at.getX() < split ? "wake" : "hardlands");
        try {
            List<Band> bands = List.of(
                    new Band(Scope.RING, "wake", 1, 6),
                    new Band(Scope.RING, "hardlands", 35, 55),
                    new Band(Scope.ENTITY, "minecraft:zombie", 20, 28));
            Zombie a = EntityType.ZOMBIE.spawn(helper.getLevel(), west, MobSpawnType.SPAWNER);
            Zombie b = EntityType.ZOMBIE.spawn(helper.getLevel(), east, MobSpawnType.SPAWNER);
            helper.assertTrue(a != null && b != null, "zombies spawn");
            int wake = MobLevelTable.bandFor(bands, a, helper.getLevel(), west).map(Band::min).orElse(0);
            int hard = MobLevelTable.bandFor(bands, b, helper.getLevel(), east).map(Band::min).orElse(0);
            helper.assertTrue(wake == 1 && hard == 35, "the wake reads 1+, the hardlands 35+: " + wake + ", " + hard);
            a.discard();
            b.discard();
            helper.succeed();
        } finally {
            ExileServices.installRings(before);
        }
    }

    /**
     * The level moves the numbers (#2250): a level 50 and a level 500 zombie are set to the common budget at their
     * levels, the later one tougher by the budget's own figures and both inside the window.
     */
    @GameTest(template = "empty")
    public static void theLevelSetsTheBudget(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Zombie early = EntityType.ZOMBIE.spawn(helper.getLevel(), pos, MobSpawnType.SPAWNER);
        Zombie late = EntityType.ZOMBIE.spawn(helper.getLevel(), pos, MobSpawnType.SPAWNER);
        helper.assertTrue(early != null && late != null, "zombies spawn");
        helper.assertTrue(MobBudgets.INSTANCE.roleOf(EntityType.ZOMBIE).isPresent(), "the zombie has a role (mob_budgets.json)");
        for (Zombie z : List.of(early, late)) {   // no leader bonus or party share: the budget's alone
            var hp = z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null) hp.removeModifiers();
        }
        helper.assertTrue(MobBudgets.normalise(early, 50) && MobBudgets.normalise(late, 500), "both are budgeted");
        var fit50 = MobBudgets.INSTANCE.fitFor(early, 50).orElseThrow();
        var fit500 = MobBudgets.INSTANCE.fitFor(late, 500).orElseThrow();
        helper.assertTrue(Math.abs(early.getMaxHealth() - fit50.health()) < 0.01 && Math.abs(late.getMaxHealth() - fit500.health()) < 0.01,
                "max health is the budget's: " + early.getMaxHealth() + " / " + fit50.health() + ", " + late.getMaxHealth() + " / " + fit500.health());
        helper.assertTrue(late.getMaxHealth() > early.getMaxHealth() * 2, "level 500 is far tougher than level 50");
        var row = com.cybersicilian.exile.rules.combat.RoleBudget.window(MobBudgets.INSTANCE.acts(), "common", 500).orElseThrow();
        helper.assertTrue(row.health().holds(fit500.health()) && row.damage().holds(fit500.damage()), "inside the common window at 500");
        float d50 = early.getPersistentData().getCompound(MobBudgets.TAG).getFloat("d");
        float d500 = late.getPersistentData().getCompound(MobBudgets.TAG).getFloat("d");
        helper.assertTrue(d500 > d50 && Math.abs(d500 / d50 - fit500.damageFactor() / fit50.damageFactor()) < 1e-3,
                "it hits harder by the budget's figure: x" + d50 + " to x" + d500);
        early.discard();
        late.discard();
        helper.succeed();
    }
}
