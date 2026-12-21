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
public final class HumpbackWhaleGameTest {
    private HumpbackWhaleGameTest() {}

    @GameTest(template = "empty")
    public static void breachAndSeason(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 2, 3);
        h.setBlock(pos.above(), Blocks.WATER);
        h.assertTrue(SeaVerbs.breachClear(h.getLevel(), h.absolutePos(pos)), "open surface permits a breach");
        h.setBlock(pos.above(2), Blocks.ICE);
        h.assertFalse(SeaVerbs.breachClear(h.getLevel(), h.absolutePos(pos)), "ice blocks a breach");
        for (int y = 1; y <= 4; y++) h.setBlock(pos.above(y), Blocks.WATER);
        h.assertFalse(SeaVerbs.breachClear(h.getLevel(), h.absolutePos(pos)), "deep water is not a surface");
        h.assertTrue(SeaVerbs.humpbackSeasonAllows(true, true), "summer permits cold water");
        h.assertFalse(SeaVerbs.humpbackSeasonAllows(true, false), "summer excludes open sea");
        h.assertFalse(SeaVerbs.humpbackSeasonAllows(false, true), "other seasons exclude cold water");
        h.assertTrue(SeaVerbs.humpbackSeasonAllows(false, false), "other seasons permit open sea");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void seeksAndEatsKrill(GameTestHelper h) {
        SeaCreature whale = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.HUMPBACK_WHALE).get(), new BlockPos(1, 2, 1));
        SeaCreature krill = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.KRILL_SWARM).get(), new BlockPos(8, 2, 1));
        whale.tickCount = (20 - whale.getId() % 20) % 20;
        h.assertTrue(krill.blockPosition().equals(SeaVerbs.tick(whale, h.getLevel())), "whale heads toward krill");
        krill.setPos(whale.getX() + 1, whale.getY(), whale.getZ());
        whale.setHealth(whale.getMaxHealth() - 8);
        SeaVerbs.tick(whale, h.getLevel());
        h.assertTrue(krill.isRemoved(), "nearby krill is eaten");
        h.assertTrue(whale.getHealth() == whale.getMaxHealth() - 4, "feeding restores health");
        h.succeed();
    }
}
