package com.cybersicilian.exile_core.families;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonArray;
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

    /** A cut, open or data-proved member names no item, so the registry check passes it by (#90). */
    @GameTest(template = "empty")
    public static void nonItemMembersAreSkipped(GameTestHelper helper) {
        var gaps = new ArrayList<String>();
        for (String key : new String[] {"cut", "open", "data", "recipe", "source"}) {
            var member = new JsonObject();
            member.addProperty(key, "x");
            FamilyTable.INSTANCE.checkMember(gaps, key, member);
        }
        if (gaps.isEmpty()) helper.succeed();
        else helper.fail("Expected no gaps for non-item members, got: " + gaps);
    }

    /** A tag from an unloaded mod is skipped like its items (#546); a loaded mod's or a `c:` tag still has to hold. */
    @GameTest(template = "empty")
    public static void onlyUnloadedModTagsAreSkipped(GameTestHelper helper) {
        var gaps = new ArrayList<String>();
        var member = new JsonObject();
        member.addProperty("item", "minecraft:andesite");
        var tags = new JsonArray();
        tags.add("nonexistent_family_test_mod:andesite"); // like chipped:andesite in a run without Chipped
        tags.add("minecraft:logs"); // loaded, and andesite isn't in it
        tags.add("c:nonexistent_family_test_tag"); // shared, always checked
        member.add("tags", tags);
        FamilyTable.INSTANCE.checkMember(gaps, "tags", member);
        boolean right = gaps.size() == 2 && gaps.stream().anyMatch(g -> g.contains("minecraft:logs"))
                && gaps.stream().anyMatch(g -> g.contains("c:nonexistent_family_test_tag"));
        if (right) helper.succeed();
        else helper.fail("Expected gaps for the loaded and shared tags only, got: " + gaps);
    }
}
