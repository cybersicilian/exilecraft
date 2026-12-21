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
public final class LeafySeaDragonGameTest {
    private LeafySeaDragonGameTest() {}

    @GameTest(template = "empty")
    public static void sheltersBesideKelp(GameTestHelper h) {
        BlockPos spot = new BlockPos(3, 3, 3);
        h.setBlock(spot, Blocks.WATER);
        h.setBlock(spot.east(), Blocks.KELP);
        SeaCreature dragon = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.LEAFY_SEA_DRAGON).get(), spot);
        BlockPos here = dragon.blockPosition();
        h.assertTrue(here.equals(SeaVerbs.tick(dragon, h.getLevel())), "holds beside a kelp top to the east");
        h.setBlock(spot.east(), Blocks.KELP_PLANT);
        h.assertTrue(here.equals(SeaVerbs.tick(dragon, h.getLevel())), "holds beside a kelp stalk");
        h.setBlock(spot.east(), Blocks.AIR);
        h.assertTrue(!SeaVerbs.besideKelp(h.getLevel(), here), "leaves shelter when kelp is removed");
        h.setBlock(new BlockPos(5, 3, 3), Blocks.KELP);
        h.setBlock(new BlockPos(4, 3, 3), Blocks.WATER);
        BlockPos shelter = SeaVerbs.kelpShelter(h.getLevel(), here);
        h.assertTrue(h.absolutePos(new BlockPos(4, 3, 3)).equals(shelter), "finds the nearest wet shelter");
        h.setBlock(new BlockPos(4, 3, 3), Blocks.STONE);
        h.assertTrue(SeaVerbs.kelpShelter(h.getLevel(), here) == null, "rejects dry or blocked neighbours");
        h.succeed();
    }
}
