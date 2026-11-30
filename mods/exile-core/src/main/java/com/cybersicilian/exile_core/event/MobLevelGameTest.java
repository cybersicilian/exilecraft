package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.LevelBands.Band;
import com.cybersicilian.exile.rules.LevelBands.Scope;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile_core.ExileCore;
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

/** Monster levels from bands (#671): the most specific band names the level, and the level moves the XP gap. */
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
        helper.assertTrue(band != null && band.min() == 45, "the creature's own band beats the dimension's: " + band);
        helper.assertTrue(MobLevelTable.bandFor(List.of(bands.get(0)), banded, helper.getLevel(), pos).map(Band::min).orElse(0) == 1,
                "with no creature band the dimension's applies");

        ServerPlayer player = MockPlayers.join(helper, "leveller");
        try {
            banded.getPersistentData().putInt(MobLevels.TAG, 50);
            plain.getPersistentData().remove(MobLevels.TAG);
            int skill = ExileXp.of(player).level(Skill.ARCHERY);
            helper.assertTrue(MobLevels.of(banded, player, Skill.ARCHERY) == 50, "the tag is the level");
            boolean plainUnbanded = MobLevelTable.INSTANCE.bandFor(plain, helper.getLevel(), pos).isEmpty();
            if (plainUnbanded) {
                helper.assertTrue(MobLevels.of(plain, player, Skill.ARCHERY) == skill, "an unbanded creature counts as your level");
            }
            double gap = SkillRules.levelGapFactor(MobLevels.of(banded, player, Skill.ARCHERY), skill);
            helper.assertTrue(gap > 1, "a level 50 monster pays more XP than one at your level: x" + gap);
            banded.discard();
            plain.discard();
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
