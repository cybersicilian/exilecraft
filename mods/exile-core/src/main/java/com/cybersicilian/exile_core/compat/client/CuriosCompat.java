package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.inventory.client.InventoryClient;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.KitButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.client.ICuriosScreen;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import top.theillusivec4.curios.common.network.client.CPacketToggleRender;

/**
 * Curios' own screen gives way to the pack's inventory, which already shows every accessory slot
 * ({@code compat/CuriosAccessories}): Curios' key opens the same inventory, and its toggle button is switched off in
 * {@code pack/config/curios-client.toml}. What Curios' screen offered comes along: each accessory that can be hidden
 * gets a small show/hide stud left of its slot (an eye, open or shut), on every inventory view. Only loaded with
 * Curios.
 */
public final class CuriosCompat {
    private CuriosCompat() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof ICuriosScreen && InventoryClient.openInstead()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(CuriosCompat::renderToggles);
    }

    private static void renderToggles(ScreenEvent.Init.Post e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        int eyeLeft = InventoryViews.eyeInset(s) + KitButton.SMALL + 1;
        for (Slot slot : s.getMenu().slots) {
            if (!(slot instanceof CurioSlot curio) || !curio.canToggleRender()) continue;
            e.addListener(new KitButton(s.getGuiLeft() + slot.x - eyeLeft, s.getGuiTop() + slot.y + 4, KitButton.SMALL,
                    () -> curio.getRenderStatus() ? HudGlyph.EYE : HudGlyph.EYE_SHUT,
                    Component.translatable("exile_core.inventory.accessory_shown"),
                    () -> PacketDistributor.sendToServer(new CPacketToggleRender(curio.getIdentifier(), curio.getSlotIndex()))));
        }
    }
}
