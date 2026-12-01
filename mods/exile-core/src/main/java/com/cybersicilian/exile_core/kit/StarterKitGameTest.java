package com.cybersicilian.exile_core.kit;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.books.SneakPlacedBooks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Nobody spawns with a guide book (Ian, 2026-12-01): the guides are on the Wake Hall library's shelves, so the
 * starter kits a first login hands out hold none.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StarterKitGameTest {
    private StarterKitGameTest() {}

    @GameTest(template = "empty")
    public static void noGuideOnFirstLogin(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        StarterKits.INSTANCE.give(player);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(SneakPlacedBooks.SNEAK_TO_PLACE) || s.is(Items.WRITTEN_BOOK)) {
                helper.fail("A first login handed out " + s.getHoverName().getString() + "; loaded kits: "
                        + StarterKits.INSTANCE.kitIds());
                return;
            }
        }
        helper.succeed();
    }
}
