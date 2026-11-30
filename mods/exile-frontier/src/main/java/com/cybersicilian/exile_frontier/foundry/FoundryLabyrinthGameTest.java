package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The labyrinth's layout for the world seeds whose first layout walls the entry in (#197, #198). Before the retry
 * these seeds reached too few rooms, the entry doubled as the Descent and first start crashed on null descent points.
 * Run with {@code ./gradlew :exile-frontier:runGameTestServer}.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FoundryLabyrinthGameTest {
    /** The maze's top for any overworld surface at or above sea level: FoundryBuilder's keeper floor less six. */
    private static final int TOP = -10;
    private static final int LAYERS = 4;

    private FoundryLabyrinthGameTest() {
    }

    @GameTest(template = "empty")
    public static void seed320HasARealDescent(GameTestHelper helper) {
        check(helper, 320L);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void seed401HasARealDescent(GameTestHelper helper) {
        check(helper, 401L);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, long worldSeed) {
        FoundryLabyrinth maze = new FoundryLabyrinth(null, helper.getLevel(), FoundryBuilder.labyrinthSeed(worldSeed),
                TOP, LAYERS, k -> null, k -> null, FoundryLabyrinth.VAULT_LOOT);
        FoundryLabyrinth.Plan plan = maze.layOut();
        helper.assertTrue(plan.rooms() >= FoundryLabyrinth.MIN_ROOMS,
                "seed " + worldSeed + " reached only " + plan.rooms() + " rooms");
        FoundryLabyrinth.Room entry = plan.entry();
        FoundryLabyrinth.Room descent = plan.descent();
        helper.assertTrue(descent != entry, "seed " + worldSeed + ": the entry doubles as the Descent");
        int apart = Math.abs(descent.cx - entry.cx) + Math.abs(descent.cz - entry.cz) + Math.abs(descent.f - entry.f);
        helper.assertTrue(apart >= FoundryLabyrinth.PITCH,
                "seed " + worldSeed + ": the Descent is only " + apart + " blocks from the entry");
    }
}
