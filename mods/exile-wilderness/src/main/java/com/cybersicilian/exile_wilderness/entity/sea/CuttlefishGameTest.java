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
public final class CuttlefishGameTest {
    private CuttlefishGameTest() {}

    @GameTest(template = "empty")
    public static void matchesFloorAndUpdates(GameTestHelper h) {
        BlockPos floor = new BlockPos(3, 1, 3);
        for (int y = 2; y <= 9; y++) h.setBlock(new BlockPos(3, y, 3), Blocks.WATER);
        h.setBlock(floor, Blocks.SAND);
        SeaCreature cuttlefish = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.CUTTLEFISH).get(), new BlockPos(3, 9, 3));
        cuttlefish.tickCount = (10 - cuttlefish.getId() % 10) % 10;
        SeaVerbs.tick(cuttlefish, h.getLevel());
        BlockPos absolute = h.absolutePos(floor);
        int sand = Blocks.SAND.defaultBlockState().getMapColor(h.getLevel(), absolute).col;
        h.assertTrue(cuttlefish.tint() == sand, "samples the floor more than five blocks below");
        h.setBlock(floor, Blocks.RED_WOOL);
        SeaVerbs.tick(cuttlefish, h.getLevel());
        int red = Blocks.RED_WOOL.defaultBlockState().getMapColor(h.getLevel(), absolute).col;
        h.assertTrue(red != sand && cuttlefish.tint() == red, "updates when the floor changes colour");
        h.succeed();
    }
}
