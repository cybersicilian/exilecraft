package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The stone table is server data, so the client tooltip and the first-stone hint read tags instead (#289): every
 * stone the table calls soft is in {@code soft_knapping_stones}, every knappable stone (not wood or bone stock) in
 * {@code hard_knapping_stones}, and no stone is in both.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class KnapTagsGameTest {
    private static final TagKey<Item> HARD = TagKey.create(Registries.ITEM, ExileTinkers.id("hard_knapping_stones"));

    private KnapTagsGameTest() {}

    @GameTest(template = "empty")
    public static void hardAndSoftTagsMatchTheStoneTable(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        for (KnapTable.Stone stone : KnapTable.stones()) {
            if (stone.medium() != Medium.STONE) continue;
            for (Item item : stone.items()) {
                ItemStack s = new ItemStack(item);
                if (s.is(Act0.SOFT_STONES) == stone.knappable() || s.is(HARD) != stone.knappable()) {
                    wrong.add(item + (stone.knappable() ? " (hard)" : " (soft)"));
                }
            }
        }
        if (!wrong.isEmpty()) {
            h.fail("Knapping tags disagree with the stone table: " + wrong);
            return;
        }
        h.succeed();
    }
}
