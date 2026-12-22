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
public final class NarwhalGameTest {
    private NarwhalGameTest() {}

    @GameTest(template = "empty")
    public static void surfaceAndPod(GameTestHelper h) {
        BlockPos first = new BlockPos(1, 2, 1);
        BlockPos second = new BlockPos(8, 2, 1);
        h.setBlock(first, Blocks.WATER);
        h.setBlock(first.above(), Blocks.WATER);
        h.setBlock(first.above(2), Blocks.ICE);
        h.setBlock(second, Blocks.WATER);
        var type = WildEntities.SEA_CREATURES.get(SeaCreature.Kind.NARWHAL).get();
        SeaCreature leader = h.spawn(type, first);
        SeaCreature follower = h.spawn(type, second);
        h.assertTrue(leader.blockPosition().equals(SeaVerbs.narwhalPodTarget(follower)), "separated narwhal follows its pod");
        h.assertTrue(SeaVerbs.narwhalPodTarget(leader) == null, "leader does not follow the younger member");
        leader.tickCount = Math.floorMod(-leader.getId(), 200);
        h.setBlock(first.above(3), Blocks.STONE);
        SeaVerbs.tick(leader, h.getLevel());
        h.assertBlockPresent(Blocks.ICE, first.above(2));
        h.setBlock(first.above(3), Blocks.AIR);
        SeaVerbs.tick(leader, h.getLevel());
        h.assertBlockPresent(Blocks.WATER, first.above(2));
        h.succeed();
    }
}
