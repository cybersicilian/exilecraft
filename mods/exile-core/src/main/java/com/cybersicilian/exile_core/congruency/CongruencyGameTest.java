package com.cybersicilian.exile_core.congruency;

import com.cybersicilian.exile.rules.congruency.CongruencyAudit;
import com.cybersicilian.exile_core.ExileCore;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The congruency audit as a game test ({@code ./gradlew runGameTestServer}): it fails while any family has a gap
 * that no documented exception covers, so new content can't slip into the pack half-wired.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CongruencyGameTest {
    /** System property: comma-separated ids of the mods on the dev run by opt-in flags only. */
    static final String OPTIONAL_MODS = "exile.congruency.optionalMods";

    private CongruencyGameTest() {}

    @GameTest(template = "empty")
    public static void everyPieceWorksWithItsSiblingsSystems(GameTestHelper helper) {
        List<CongruencyAudit.Gap> gaps = Congruency.run(helper.getLevel().getServer(), optionalMods());
        if (gaps.isEmpty()) {
            helper.succeed();
            return;
        }
        String first = gaps.stream().limit(10).map(g -> g.family() + ":" + g.member() + " lacks " + g.trait())
                .collect(Collectors.joining("; "));
        helper.fail(gaps.size() + " congruency gaps (logs/exile-congruency.txt has all): " + first);
    }

    /**
     * The mods a {@code -Pwith...} flag put on this dev run (build.gradle passes their ids): they come without the
     * pack's data pack, so their raw recipes and tags aren't what the pack ships, and the audit leaves them out (#1064).
     */
    static Set<String> optionalMods() {
        Set<String> out = new HashSet<>();
        for (String id : System.getProperty(OPTIONAL_MODS, "").split(",")) {
            if (!id.isBlank() && ModList.get().isLoaded(id.strip())) out.add(id.strip());
        }
        if (!out.isEmpty()) ExileCore.LOGGER.info("Congruency GameTest leaves out the dev run's optional mods {}", out);
        return out;
    }
}
