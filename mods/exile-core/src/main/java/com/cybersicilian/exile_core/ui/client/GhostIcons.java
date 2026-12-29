package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.ui.GhostSlot;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Draws the ghost icons of {@link GhostSlot} (the pack-wide rule): over every empty, active slot that only takes
 * certain items, a picture of what goes there under a veil of the slot's own grey, so it reads as a hint and never
 * as an item. Our own slots implement {@link GhostSlot}; vanilla slots that take only certain things and show no
 * icon of their own get one from the rules below. Other mods' slots get rules from their compat code through
 * {@link #register} (Exile Tinkers: {@code compat/client/TinkersGhostIcons}), or, needing no code, a line of data in
 * {@code assets/<ns>/exile_ghosts/} ({@link GhostTable}; the pack's audit of other mods' screens, #277, is there).
 */
public final class GhostIcons {
    /** What one rule shows for a slot, or null when the rule does not cover it. */
    @FunctionalInterface
    public interface Rule {
        @Nullable
        List<ItemStack> ghosts(AbstractContainerMenu menu, Slot slot);
    }

    /** The slot's dark, mostly opaque, laid over the item so it is faint. */
    private static final int VEIL = DuskArt.argb(Dusk.SLOT, 176);
    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();

    private GhostIcons() {}

    public static void register(Rule rule) { RULES.add(rule); }

    /** What a solid-fuel slot shows, the same in every screen (vanilla furnaces, and other mods' rules). */
    public static List<ItemStack> fuel() { return Vanilla.FUEL; }

    public static void init(IEventBus modBus) {
        register(GhostIcons::vanilla);
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(new GhostTable()));
        NeoForge.EVENT_BUS.addListener(GhostIcons::draw);
    }

    /** A recipe or slot hint uses the item's shape without a count, rank or durability overlay. */
    public static void drawSample(GuiGraphics g, ItemStack sample, int x, int y) {
        g.renderFakeItem(sample, x, y);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x, y, x + 16, y + 16, VEIL);
        g.pose().popPose();
    }

    private static void draw(ContainerScreenEvent.Render.Foreground e) {
        AbstractContainerMenu menu = e.getContainerScreen().getMenu();
        GuiGraphics g = e.getGuiGraphics();
        Map<Integer, GhostTable.Entry> table = GhostTable.forMenu(menu);
        for (Slot slot : menu.slots) {
            if (!slot.isActive() || slot.hasItem() || slot.getNoItemIcon() != null) continue;
            List<ItemStack> ghosts = ghostsFor(menu, slot);
            GhostTable.Entry data = ghosts == null && table != null ? table.get(slot.index) : null;
            if (data != null && data.sprite != null) {
                g.blitSprite(data.sprite, slot.x, slot.y, 16, 16); // a silhouette, faint already, as vanilla's are
                continue;
            }
            if (data != null) ghosts = data.stacks();
            if (ghosts == null || ghosts.isEmpty()) continue;
            ItemStack show = ghosts.get((int) ((Util.getMillis() / 1000L) % ghosts.size()));
            drawSample(g, show, slot.x, slot.y);
        }
    }

    @Nullable
    private static List<ItemStack> ghostsFor(AbstractContainerMenu menu, Slot slot) {
        if (slot instanceof GhostSlot gs) return gs.ghostItems();
        for (Rule r : RULES) {
            List<ItemStack> out = r.ghosts(menu, slot);
            if (out != null) return out;
        }
        return null;
    }

    // --- vanilla slots that take only certain things and draw nothing in the empty slot -------------------------

    /** Built on first use, after the item registry is frozen. */
    private static final class Vanilla {
        static final List<ItemStack> FUEL = List.of(new ItemStack(Items.COAL), new ItemStack(Items.CHARCOAL));
        static final List<ItemStack> BREWING = List.of(new ItemStack(Items.NETHER_WART));
        static final List<ItemStack> BEACON = List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT),
                new ItemStack(Items.EMERALD), new ItemStack(Items.DIAMOND));
    }

    @Nullable
    private static List<ItemStack> vanilla(AbstractContainerMenu menu, Slot slot) {
        Container c = slot.container;
        if (c instanceof Inventory) return null;
        int i = slot.getContainerSlot();
        // Furnace, smoker and blast furnace: the fuel slot (the flame on the background is not a fuel picture).
        if (menu instanceof AbstractFurnaceMenu && i == AbstractFurnaceMenu.FUEL_SLOT) return Vanilla.FUEL;
        // Brewing stand: the ingredient slot (the bottles and the blaze powder already have pictures).
        if (menu instanceof BrewingStandMenu && i == 3) return Vanilla.BREWING;
        // Beacon: the payment slot.
        if (menu instanceof BeaconMenu && i == 0) return Vanilla.BEACON;
        return null;
    }
}
