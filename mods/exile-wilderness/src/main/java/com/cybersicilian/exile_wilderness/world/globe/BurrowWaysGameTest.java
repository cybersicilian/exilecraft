package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_core.world.structure.Descents;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The overworld's burrows as ways down (#2764): a dug burrow is written down once, and a guide near it hears of it
 * through Exile Core's {@link Descents}, at the rim beside the hole; one out of reach is not offered, nor any in the
 * hive. Far out past the globe's edge, so the world's own burrows don't answer.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class BurrowWaysGameTest {
    private BurrowWaysGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDugBurrowIsAWayDown(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        BlockPos top = new BlockPos(50_000 + helper.getLevel().getRandom().nextInt(1_000), 70, 50_000);
        BurrowIndex.dug(top);
        BurrowIndex.dug(top);
        BurrowIndex.file(server);
        long copies = BurrowIndex.get(server).tops.stream().filter(t -> t == top.asLong()).count();
        helper.assertTrue(copies == 1, "a burrow filed twice is written down " + copies + " times");
        List<Descents.Way> near = BurrowWays.near(server.overworld(), top.offset(100, 0, 0));
        helper.assertTrue(near.stream().anyMatch(w -> w.kind().equals(BurrowWays.KIND) && w.at().equals(Burrows.rim(top))),
                "the burrow is not offered at its rim: " + near);
        helper.assertTrue(BurrowWays.near(server.overworld(), top.offset((int) BurrowWays.KNOWN + 100, 0, 0)).stream()
                .noneMatch(w -> w.at().equals(Burrows.rim(top))), "a burrow out of reach was offered");
        if (server.getLevel(GlobeLayers.HIVE) != null) {
            helper.assertTrue(BurrowWays.near(server.getLevel(GlobeLayers.HIVE), top).isEmpty(), "a burrow was offered as a way down from the hive");
        }
        BurrowIndex.get(server).tops.remove(top.asLong());
        helper.succeed();
    }
}
