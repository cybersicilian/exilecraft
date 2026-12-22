package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class YetiCrabGameTest {
    private YetiCrabGameTest() {}

    @GameTest(template = "empty")
    public static void needsAndKeepsNearHeat(GameTestHelper h) {
        BlockPos crabPos = new BlockPos(5, 2, 5);
        BlockPos tip = new BlockPos(5, 9, 5);
        h.setBlock(crabPos, Blocks.WATER);
        BlockPos absolute = h.absolutePos(crabPos);
        h.assertFalse(SeaVerbs.spawns(SeaCreature.Kind.YETI_CRAB, h.getLevel(), absolute), "cold water is not habitat");
        h.setBlock(tip, Blocks.MAGMA_BLOCK);
        h.assertTrue(SeaVerbs.spawns(SeaCreature.Kind.YETI_CRAB, h.getLevel(), absolute), "a tall smoker is habitat");
        SeaCreature crab = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.YETI_CRAB).get(), crabPos);
        crab.home = absolute;
        for (int i = 0; i < 100; i++) {
            BlockPos destination = crab.wander(h.getLevel());
            h.assertTrue(SeaVerbs.hotNear(h.getLevel(), destination, 6), "wander stays near heat");
        }
        h.setBlock(tip, Blocks.BASALT);
        h.assertFalse(SeaVerbs.spawns(SeaCreature.Kind.YETI_CRAB, h.getLevel(), absolute), "a dead smoker is not habitat");
        h.succeed();
    }
}
