package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hud.client.HudBadge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudStrip;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile_core.inventory.client.InventoryClient;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.KitButton;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.client.ICuriosScreen;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import top.theillusivec4.curios.common.network.client.CPacketToggleRender;

/**
 * Curios' own screen gives way to the pack's inventory, which already shows every accessory slot
 * ({@code compat/CuriosAccessories}): Curios' key opens the same inventory, and its toggle button is switched off in
 * {@code pack/config/curios-client.toml}. What Curios' screen offered comes along: each accessory that can be hidden
 * gets a small show/hide stud left of its slot (an eye, open or shut), on every inventory view. What you wear also
 * shows on the worn strip right of the hotbar ({@link HudStrip}), with any cooldown. Only loaded with Curios.
 */
public final class CuriosCompat {
    private CuriosCompat() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof ICuriosScreen && InventoryClient.openInstead()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(CuriosCompat::renderToggles);
        com.cybersicilian.exile_core.ui.client.dusk.GearCompare.add(CuriosCompat::inPlaceOf);
        HudStrip.add(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "curios"), HudStrip.ORDER_CURIOS, CuriosCompat::worn);
    }

    /** The ammo rows are a store, not something worn: the hotbar's weapon shows what they feed. */
    static final Set<String> NOT_WORN = Arrays.stream(Ammo.Kind.values()).map(Ammo.Kind::slot).collect(Collectors.toSet());

    /** Every accessory worn in a Curios slot, in Curios' slot order, for the plate's side strip (#281). */
    static List<HudBadge> worn(LocalPlayer p, float partialTick) {
        Map<String, ICurioStacksHandler> curios = CuriosApi.getCuriosInventory(p).map(h -> h.getCurios()).orElse(Map.of());
        List<HudBadge> out = new ArrayList<>();
        for (Map.Entry<String, ICurioStacksHandler> e : curios.entrySet()) {
            if (NOT_WORN.contains(e.getKey())) continue;
            IDynamicStackHandler stacks = e.getValue().getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack s = stacks.getStackInSlot(i);
                if (!s.isEmpty()) out.add(HudBadge.worn(s, p.getCooldowns().getCooldownPercent(s.getItem(), partialTick)));
            }
        }
        return out;
    }

    /** What is worn in the Curios slots the stack could go in, for comparing it. */
    private static List<ItemStack> inPlaceOf(net.minecraft.world.entity.player.Player p, ItemStack stack) {
        Map<String, ICurioStacksHandler> curios = CuriosApi.getCuriosInventory(p).map(h -> h.getCurios()).orElse(Map.of());
        List<ItemStack> out = new ArrayList<>();
        // Curios 9.6.1 tests every registered slot in getItemStackSlots, even ones with
        // nothing to compare. Apply the same validators to occupied inventory slots only.
        if (curios.isEmpty()) return out;
        var types = CuriosApi.getEntitySlots(p);
        for (var entry : curios.entrySet()) {
            String id = entry.getKey();
            if (NOT_WORN.contains(id)) continue;
            var type = types.get(id);
            if (type == null) continue;
            IDynamicStackHandler stacks = entry.getValue().getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack worn = stacks.getStackInSlot(i);
                if (worn.isEmpty()) continue;
                int index = i;
                if (ComparisonSlot.accepts(id, () -> CuriosApi.testCurioPredicates(type.getValidators(),
                        new SlotResult(new SlotContext(id, p, index, false, true), stack)))) {
                    out.add(worn);
                }
            }
        }
        return out;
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
