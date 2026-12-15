package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.cue.Dialogues;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Caretaker's "what next" answer (#3321; data/exile_frontier/exile/dialogue/caretaker.json, node {@code next}):
 * it names the first rung still standing, so it speaks of the Tolling Ring until that boss's flag is set and of the
 * Splinter Matriarch after. The world's flags are put back as they were found.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CaretakerTalkGameTest {
    private static final String RING = "boss/tolling_ring";
    private static final String MATRIARCH = "boss/splinter_matriarch";

    private CaretakerTalkGameTest() {
    }

    @GameTest(template = "empty")
    public static void theNextLineMovesOnWhenARungFalls(GameTestHelper helper) {
        CaretakerEntity caretaker = helper.spawnWithNoFreeWill(FrontierRegistries.CARETAKER.get(), new BlockPos(1, 2, 1));
        FoundryData data = FoundryData.get(helper.getLevel().getServer());
        boolean ring = data.hasFlag(RING);
        boolean matriarch = data.hasFlag(MATRIARCH);
        ServerPlayer p = MockPlayers.join(helper, "caretaker_next");
        try {
            data.clearFlag(RING);
            data.clearFlag(MATRIARCH);
            Optional<String> first = Dialogues.lineAt(p, CaretakerEntity.TALK, "next", caretaker);
            if (first.isEmpty()) { helper.fail("the Caretaker's talk did not load, or its next node says nothing"); return; }
            if (!first.get().endsWith(".next.tolling_ring")) {
                helper.fail("with every rung standing it points at " + first.get() + ", not the Tolling Ring");
                return;
            }
            data.setFlag(RING);
            Optional<String> second = Dialogues.lineAt(p, CaretakerEntity.TALK, "next", caretaker);
            if (second.isEmpty() || !second.get().endsWith(".next.splinter_matriarch")) {
                helper.fail("with the Tolling Ring fallen it points at " + second.orElse("nothing")
                        + ", not the Splinter Matriarch");
                return;
            }
        } finally {
            if (ring) data.setFlag(RING); else data.clearFlag(RING);
            if (matriarch) data.setFlag(MATRIARCH); else data.clearFlag(MATRIARCH);
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
