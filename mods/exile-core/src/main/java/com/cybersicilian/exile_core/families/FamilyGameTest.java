package com.cybersicilian.exile_core.families;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FamilyGameTest {
    private FamilyGameTest() {}

    @GameTest(template = "empty")
    public static void everyVariantHasItsMembersAndTags(GameTestHelper helper) {
        var gaps = FamilyTable.INSTANCE.gaps();
        var todo = FamilyTable.INSTANCE.unlisted();
        if (!todo.isEmpty()) ExileCore.LOGGER.info("Family inventory: {} required members not listed yet, e.g. {}", todo.size(),
                String.join("; ", todo.stream().limit(5).toList()));
        if (gaps.isEmpty()) helper.succeed();
        else helper.fail(gaps.size() + " family gaps: " + String.join("; ", gaps.stream().limit(10).toList()));
    }

    @GameTest(template = "empty")
    public static void onlyUnloadedModMembersAreSkipped(GameTestHelper helper) {
        var gaps = new ArrayList<String>();
        var member = new JsonObject();
        member.addProperty("item", "exile_core:nonexistent_family_test_item");
        FamilyTable.INSTANCE.checkMember(gaps, "loaded", member);
        member.addProperty("item", "nonexistent_family_test_mod:nonexistent_item");
        FamilyTable.INSTANCE.checkMember(gaps, "unloaded", member);
        if (gaps.size() != 1 || !gaps.getFirst().contains("exile_core:nonexistent_family_test_item")) {
            helper.fail("Expected only the loaded mod's missing item, got: " + gaps);
        } else helper.succeed();
    }
}
