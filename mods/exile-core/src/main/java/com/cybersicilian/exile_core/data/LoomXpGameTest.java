package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Weaving a banner pattern at the vanilla loom pays Tailoring (#829, mixin/LoomResultMixin). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LoomXpGameTest {
    private static final int RESULT = 3;

    private LoomXpGameTest() {}

    @GameTest(template = "empty")
    public static void aLoomCraftPaysTailoring(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "weaver");
        try {
            LoomMenu loom = new LoomMenu(1, player.getInventory(),
                    ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
            player.containerMenu = loom;
            loom.getBannerSlot().set(new ItemStack(Items.WHITE_BANNER));
            loom.getDyeSlot().set(new ItemStack(Items.RED_DYE));
            loom.slotsChanged(loom.getBannerSlot().container);
            helper.assertTrue(loom.clickMenuButton(player, 0), "the loom offers a plain pattern");
            helper.assertFalse(loom.getResultSlot().getItem().isEmpty(), "the loom shows a woven banner");
            long before = ExileXp.of(player).xp(Skill.TAILORING);
            loom.clicked(RESULT, 0, ClickType.QUICK_MOVE, player);
            long after = ExileXp.of(player).xp(Skill.TAILORING);
            helper.assertTrue(after > before, "Tailoring XP " + before + " -> " + after);
            helper.succeed();
        } finally {
            player.containerMenu = player.inventoryMenu;
            MockPlayers.leave(player);
        }
    }
}
