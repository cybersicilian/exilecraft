package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile_command.post.Defences;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What the Command Post is told of a town (#1908): with nobody coming, the edge is read on all eight sides, no side is
 * struck and no role named; an oak plank roof under the open sky counts as a roof a fire-thrower lights, a stone one not.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PostSurveyGameTest {
    private PostSurveyGameTest() {
    }

    @GameTest(template = "empty")
    public static void thePostIsToldEverySideOfAQuietTown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(2, 2, 2));
        Optional<Defences.Survey> s = CommandDefence.survey(level, center, UUID.randomUUID());
        h.assertTrue(s.isPresent(), "a survey for any town");
        h.assertTrue(s.get().fronts().size() == Approach.SIDES && s.get().barriers().size() == Approach.SIDES,
                "eight stretches and where each barrier stands: " + s.get());
        h.assertTrue(s.get().side() == -1 && s.get().named().isEmpty() && s.get().aims().isEmpty(), "nobody is coming: " + s.get());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aPlankRoofBurnsAndAStoneOneDoesNot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(2, 2, 2));
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 3, z), Blocks.STONE_BRICKS);
        int stone = CommandDefence.burningRoofs(level, center);
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 3, z), Blocks.OAK_PLANKS);
        int planks = CommandDefence.burningRoofs(level, center);
        h.assertTrue(planks >= stone + 25, "25 plank tops burn where stone didn't: " + stone + " then " + planks);
        h.succeed();
    }
}
