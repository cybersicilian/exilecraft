package com.cybersicilian.exile_core.compat.irons;

import io.redspace.ironsspellbooks.block.scroll_forge.ScrollForgeTile;
import io.redspace.ironsspellbooks.gui.scroll_forge.ScrollForgeMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The Iron's half of StationXpGameTest's scroll forge check (#99); loaded only when Iron's is. */
public final class ScrollForgeChecks {
    private ScrollForgeChecks() {}

    private static final BlockPos AT = new BlockPos(1, 1, 1);

    public static void placeForge(GameTestHelper helper) {
        helper.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "scroll_forge")));
    }

    /** Takes a scroll from the forge's result slot, as a click does: the slot's {@code onTake} is the act. */
    public static void write(GameTestHelper helper, ServerPlayer p) {
        if (!(helper.getBlockEntity(AT) instanceof ScrollForgeTile forge)) throw new GameTestAssertException("No scroll forge");
        ScrollForgeMenu menu = new ScrollForgeMenu(1, p.getInventory(), forge);
        menu.getResultSlot().onTake(p, ItemStack.EMPTY);
    }
}
