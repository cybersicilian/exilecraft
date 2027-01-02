package com.cybersicilian.exile_core.compat.guns.client;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.anim.HeldCondition;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.compat.guns.IronsArmsAmmo;
import com.cybersicilian.exile_core.compat.guns.PackAmmo;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.nukateam.ntgl.client.util.handler.ClientReloadHandler;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.util.util.InventoryUtil;
import com.nukateam.ntgl.common.util.util.WeaponModifierHelper;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import io.redspace.irons_artifice.item.BulletContainerItem;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.MagazineContents;
import io.redspace.irons_artifice.utils.IronsArtificeTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** One read of the live magazine per tick drives both the reload gesture and the counter. */
@EventBusSubscriber(modid = "exile_core", value = Dist.CLIENT)
public final class GunReadout {
    private static final HeldCondition RELOAD = new HeldCondition("combat/gun_reloading");
    private static final boolean IRONS = ModList.get().isLoaded("irons_artifice");
    private static final boolean NTGL = ModList.get().isLoaded("ntgl");
    private static Reading current;
    private static int before;
    private static boolean gained;
    private record Reading(InteractionHand hand, int slot, ItemStack gun, int loaded, int capacity,
                           int reserve, int packed, boolean cells, boolean loading) {
        boolean same(Reading other) {
            return other != null && hand == other.hand && slot == other.slot && gun.is(other.gun.getItem());
        }
    }

    private static Reading read(LocalPlayer player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        if (gun.isEmpty()) return null;
        int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
        if (IRONS && Iron.matches(gun)) return Iron.read(player, hand, slot, gun);
        return NTGL && Create.matches(gun) ? Create.read(player, hand, slot, gun) : null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        Reading next = null;
        if (player != null && !player.isSpectator()) {
            next = read(player, InteractionHand.MAIN_HAND);
            if (next == null || !next.loading) {
                Reading off = read(player, InteractionHand.OFF_HAND);
                if (next == null || off != null && off.loading) next = off;
            }
        }
        boolean same = next != null && next.same(current);
        if (!same) RELOAD.set(false);
        if (next != null && next.loading) {
            if (RELOAD.set(true)) {
                before = same ? current.loaded : next.loaded;
                gained = false;
                Moves.moment("combat/gun_reload");
            }
            gained |= next.loaded > before;
        } else if (RELOAD.set(false) && same && (gained || next.loaded > before)) {
            Moves.moment("combat/gun_chamber");
        }
        current = next;
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (current == null || mc.options.hideGui || mc.screen != null || mc.player == null
                || mc.player.getItemInHand(current.hand) != current.gun) return;
        var gui = event.getGuiGraphics();
        String text = (current.loading ? "↻ " : "") + current.loaded + "/" + current.capacity
                + (current.cells ? "  ⚡ " : "  + ") + current.reserve
                + (current.packed > 0 ? "  Pack " + current.packed : "");
        int x = gui.guiWidth() - mc.font.width(text) - 8;
        int y = gui.guiHeight() - 42;
        gui.fill(x - 23, y - 4, gui.guiWidth() - 4, y + 12, 0x99000000);
        gui.renderItem(current.gun, x - 21, y - 4);
        gui.drawString(mc.font, text, x, y, current.loaded == 0 ? 0xffff9866 : 0xfff4ebd4);
        gui.fill(x, y + 9, x + mc.font.width(text) * Math.clamp(current.loaded, 0, current.capacity)
                / current.capacity, y + 10, 0xffe5b368);
    }

    // Isolate optional mod classes from the event subscriber.
    private static class Iron {
        static boolean matches(ItemStack gun) { return gun.getItem() instanceof GunItem; }
        static Reading read(LocalPlayer p, InteractionHand hand, int slot, ItemStack gun) {
            int capacity = ((GunItem) gun.getItem()).magazineCapacity();
            if (capacity <= 0) return null;
            boolean cells = ChargeCells.firesCells(gun);
            int reserve = cells ? ChargeCells.rounds(p) : IronsArmsAmmo.count(p);
            if (!cells) for (var stack : p.getInventory().items) {
                if (stack.getItem() instanceof BulletContainerItem) reserve += BulletContainerItem.count(stack);
                else if (stack.is(IronsArtificeTags.AMMO)) reserve += stack.getCount();
            }
            return new Reading(hand, slot, gun, MagazineContents.has(gun) ? MagazineContents.get(gun).count() : 0,
                    capacity, reserve, PackAmmo.stored(p, cells ? PackAmmo.CELLS : PackAmmo.BULLETS), cells, GunItem.isReloading(gun));
        }
    }

    private static class Create {
        static boolean matches(ItemStack gun) {
            return gun.getItem() instanceof com.nukateam.ntgl.common.foundation.item.WeaponItem;
        }
        static Reading read(LocalPlayer p, InteractionHand hand, int slot, ItemStack gun) {
            var data = new WeaponData(gun, p);
            var ammo = WeaponStateHelper.getCurrentAmmo(data);
            if (ammo == null || WeaponStateHelper.isAmmoIgnored(data)) return null;
            int capacity = WeaponModifierHelper.getMaxAmmo(data);
            if (capacity <= 0) return null;
            int reserve = 0;
            for (var stacks : java.util.List.of(p.getInventory().items, AmmoSlots.stacks(p, Ammo.Kind.BULLETS))) {
                for (ItemStack stack : stacks) {
                    if (!stack.isEmpty() && InventoryUtil.isAmmo(stack, ammo))
                        reserve += ammo.getValue(stack) * stack.getCount();
                }
            }
            return new Reading(hand, slot, gun, WeaponStateHelper.getAmmoCount(data), capacity,
                    reserve, PackAmmo.stored(p, ammo.getId()), false, ClientReloadHandler.get().isReloading(p, hand));
        }
    }
}
