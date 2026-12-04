package com.cybersicilian.exile_core.kit;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The starter kits decode against the live registries, reach the inventory, and are handed out only once. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StarterKitGameTest {
    private static final String GUIDE_KIT = "exile_core:survivalist_guide";

    private StarterKitGameTest() {}

    @GameTest(template = "empty")
    public static void survivalistGuideOnce(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        StarterKits.INSTANCE.give(player);
        if (!player.getData(StarterKits.RECEIVED).has(GUIDE_KIT)) {
            helper.fail("The guide kit was not marked received; loaded kits: " + StarterKits.INSTANCE.kitIds());
            return;
        }
        int books = countGuides(player);
        if (books != 1) {
            helper.fail("Expected one Survivalist's Guide after the first login, found " + books);
            return;
        }
        StarterKits.INSTANCE.give(player);
        if (countGuides(player) != 1) {
            helper.fail("A second login handed the guide out again");
            return;
        }
        helper.succeed();
    }

    private static int countGuides(Player player) {
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            WrittenBookContent book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (s.is(Items.WRITTEN_BOOK) && book != null && book.title().raw().equals("Survivalist's Guide")
                    && book.pages().size() > 10) {
                n += s.getCount();
            }
        }
        return n;
    }
}
