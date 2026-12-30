package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Frontier's Builder and its commissions (#459) load from data in a real server. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BuilderCommissionsGameTest {
    private static final ResourceLocation BUILDER = ResourceLocation.fromNamespaceAndPath("exile_frontier", "builder");
    private static final int BRIEFS = 6;

    private BuilderCommissionsGameTest() {
    }

    @GameTest(template = "empty")
    public static void theBuilderArrivesAndPostsEveryBrief(GameTestHelper helper) {
        helper.assertTrue(ResidentDefinitions.get(BUILDER) != null, "the Builder is not a specialist");
        int posted = Commissions.by(BUILDER).size();
        helper.assertTrue(posted == BRIEFS, "the Builder posts " + posted + " briefs, not " + BRIEFS);
        long fittings = Commissions.by(BUILDER).stream()
                .flatMap(e -> e.getValue().furnishing().stream()).distinct().count();
        helper.assertTrue(fittings == BRIEFS, "expected one distinct first-payment fitting per brief, found " + fittings);
        helper.succeed();
    }
}
