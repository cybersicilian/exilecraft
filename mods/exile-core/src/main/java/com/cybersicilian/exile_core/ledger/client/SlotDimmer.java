package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks;
import net.minecraft.world.entity.player.Inventory;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * The Catalogue's search, seen in an open container (#1771, what EMI's search highlight did): while the Catalogue's
 * search line holds words, every slot whose stack they don't find is dimmed, empty ones too, so the matches stand out.
 * The clear key (Backspace, a screen key in {@code exile_keys/pack.json}) empties the search and the dimming with it.
 * Only this draws it: JEI shows nothing.
 */
final class SlotDimmer {
    static final KeyMapping CLEAR = new KeyMapping("key.exile_core.clear_search", KeyConflictContext.GUI, InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_BACKSPACE, "key.categories.exile_core");
    /** Dark over the slot, as {@code GhostIcons}' veil: the item still shows faintly. */
    private static final int DIM = 0xB00E0A08;
    /** Over the items and their counts, under the carried stack and the tooltip. */
    private static final float Z = 300;

    private static String typed = "";
    private static Predicate<Catalogue.Entry> filters;
    private static int generation;
    private static Query query = Query.of("");
    /** Whether the search finds a stack, by its item and components; read once per search, since a tooltip is slow. */
    private static final Map<Integer, Boolean> FOUND = new HashMap<>();

    private SlotDimmer() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(CLEAR));
        NeoForge.EVENT_BUS.addListener(SlotDimmer::draw);
        NeoForge.EVENT_BUS.addListener(SlotDimmer::onKey);
    }

    static void disconnected() { FOUND.clear(); filters = null; }

    /** The Catalogue's search as it stands. */
    private static Query query() {
        String now = CataloguePage.search().typed();
        var selected = CataloguePage.filters();
        if (!now.equals(typed) || selected != filters || generation != Catalogue.generation()) {
            filters = selected;
            generation = Catalogue.generation();
            typed = now;
            query = Query.of(now);
            FOUND.clear();
        }
        return query;
    }

    private static void draw(ContainerScreenEvent.Render.Foreground e) {
        Query q = query();
        boolean junk=FightSync.clientHas(OddJobsWaveNinePerks.JUNK_SENSE);
        boolean searching = !InventoryCatalogue.folded(e.getContainerScreen()) && (!q.empty() || filters != null);
        if (!searching && !junk) return;
        GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, Z);
        for (Slot slot : e.getContainerScreen().getMenu().slots) {
            if (!slot.isActive()) continue;
            var stack=slot.getItem();
            if (junk && !(slot.container instanceof Inventory) && !stack.isEmpty()
                    && OddJobsWaveNinePerks.isRummageJunk(stack)) {
                g.fill(slot.x,slot.y,slot.x+16,slot.y+16,0x9C707070);
                g.fill(slot.x+1,slot.y+1,slot.x+6,slot.y+3,0xFFE0E0E0);
            }
            if (searching && !finds(q,stack)) g.fill(slot.x,slot.y,slot.x+16,slot.y+16,DIM);
        }
        g.pose().popPose();
    }

    private static boolean finds(Query q, ItemStack stack) {
        if (stack.isEmpty()) return false;
        return FOUND.computeIfAbsent(ItemStack.hashItemAndComponents(stack), h -> {
            var entry = Catalogue.words(ItemThing.of(stack));
            return (filters == null || filters.test(entry)) && q.finds(entry);
        });
    }

    private static void onKey(ScreenEvent.KeyPressed.Pre e) {
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> screen) || InventoryCatalogue.folded(screen)
                || !CataloguePage.search().active()) return;
        if (screen.getFocused() instanceof EditBox box && box.isFocused()) return;   // typing
        if (!CLEAR.isActiveAndMatches(InputConstants.getKey(e.getKeyCode(), e.getScanCode()))) return;
        CataloguePage.search().find("");
        e.setCanceled(true);
    }
}
