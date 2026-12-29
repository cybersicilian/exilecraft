package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.recipes.page.Page;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * What can be made at once of what is carried: with bare hands, or on the screen the Ledger was opened over. Worked out a
 * little each frame and begun again whenever what is carried changes. Client side.
 */
public final class MakeNow {
    private static final long SLICE_NS = 2_000_000;
    private static final long HELD_MS = 1000;

    /** Something to try: whether what is carried makes it, and what it makes. */
    private record Try(List<Things> in, Things out, Predicate<Screen> here) {}

    private static List<Try> tries = new ArrayList<>();
    private static Iterator<Try> preparing;
    private static ClientLevel level;
    private static int at;
    private static Screen over;
    private static List<Thing> held;
    private static long heldAt;
    private static Map<String, Integer> carried = Map.of();
    private static Map<String, Thing> found = new LinkedHashMap<>();
    private static List<Thing> shown = List.of();

    private MakeNow() {}

    /** Recheck already indexed candidates even if the new sleeper has the same inventory. */
    static void discoveryChanged() {
        found.clear();
        shown = List.of();
        at = 0;
        held = null;
    }

    static void reload() {
        level = null;
        tries = new ArrayList<>();
        preparing = null;
        at = 0;
        over = null;
        asked = null;
        crafts = false;
        held = null;
        carried = Map.of();
        found = new LinkedHashMap<>();
        shown = List.of();
    }

    public static List<Thing> at(Screen screen) { return at(screen, Util.getNanos() + SLICE_NS); }

    public static List<Thing> at(Screen screen, long until) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (level != null) reload();
            return List.of();
        }
        // CataloguePage advances the writers a slice at a time. pages() would finish all of them here.
        if (!RecipeBook.isWarmed()) return List.of();
        if (Util.getNanos() >= until) return level == mc.level && screen == over ? shown : List.of();
        boolean first = level != mc.level;
        if (first) {
            reload();
            level = mc.level;
        }
        Map<String, Integer> now = carried(screen);
        if (screen != over || !now.equals(carried)) {
            if (screen != over) shown = List.of();
            over = screen;
            carried = now;
            found = new LinkedHashMap<>();
            at = 0;
        }
        if (first || at < tries.size() || preparing != null) {
            if (first) preparing = candidates(level).iterator();
            while (Util.getNanos() < until) {
                if (at < tries.size()) {
                    look(tries.get(at++));
                } else if (preparing != null && preparing.hasNext()) {
                    Try next = preparing.next();
                    if (next != null) tries.add(next);
                } else {
                    preparing = null;
                    break;
                }
            }
            if ((preparing == null && at == tries.size()) || found.size() > shown.size()) {
                shown = List.copyOf(found.values());
            }
        }
        return shown;
    }

    private static void look(Try t) {
        Thing out = t.out.first();
        if (found.containsKey(out.key()) || !enough(t.in) || !Known.visible(out) || !t.here.test(over)) return;
        found.put(out.key(), out.times(1));
    }

    private static boolean enough(List<Things> in) {
        if (in.stream().anyMatch(i -> i.options().stream().noneMatch(o -> carried.getOrDefault(o.key(), 0) >= i.amount()))) return false;
        Map<String, Integer> left = new HashMap<>(carried);
        for (Things i : in) {
            Thing use = i.options().stream().filter(o -> left.getOrDefault(o.key(), 0) >= i.amount()).findFirst().orElse(null);
            if (use == null) return false;
            left.merge(use.key(), (int) -i.amount(), Integer::sum);
        }
        return true;
    }

    /** What the player carries, in whichever slots, and what the open screen crafts from. */
    private static Map<String, Integer> carried(Screen screen) {
        Map<String, Integer> out = new HashMap<>();
        Minecraft mc = Minecraft.getInstance();
        for (ItemStack s : mc.player.getInventory().items) add(out, s);
        if (screen instanceof AbstractContainerScreen<?> c && c.getMenu() instanceof com.cybersicilian.exile_core.inventory.CarriedSlots from) {
            for (Slot s : from.carriedSlots()) if (s.container != mc.player.getInventory()) add(out, s.getItem());
        }
        if (screen instanceof AbstractContainerScreen<?> c) {
            if (held == null || screen != over || Util.getMillis() - heldAt > HELD_MS) {
                held = RecipeBook.holds(c);
                heldAt = Util.getMillis();
            }
            held.forEach(t -> out.merge(t.key(), (int) Math.min(Integer.MAX_VALUE / 2, t.amount()), Integer::sum));
        }
        return out;
    }

    private static void add(Map<String, Integer> to, ItemStack s) {
        if (!s.isEmpty()) to.merge(ItemThing.of(s).key(), s.getCount(), Integer::sum);
    }

    /** One raw recipe per iterator step, even when it cannot be offered. */
    private static Stream<Try> candidates(ClientLevel from) {
        return Stream.concat(RecipeBook.pages().stream().map(MakeNow::packCandidate),
                from.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                        .map(holder -> craftingCandidate(from, holder)));
    }

    private static Try packCandidate(Page page) {
        if (!page.plans()) return null;
        List<Things> in = page.inputs().stream().filter(i -> !i.isEmpty()).toList();
        Things makes = page.outputs().stream().filter(o -> !o.isEmpty()).findFirst().orElse(null);
        return makes == null ? null : new Try(in, makes,
                screen -> page.byHand() || screen instanceof AbstractContainerScreen<?> c && page.fill(c) != null);
    }

    private static Try craftingCandidate(ClientLevel from, RecipeHolder<?> holder) {
        var recipe = holder.value();
        Things makes = Things.of(recipe.getResultItem(from.registryAccess()));
        if (recipe.isSpecial() || makes.isEmpty() || RecipeBook.hidden(makes.first())) return null;
        List<Things> in = recipe.getIngredients().stream().filter(i -> !i.isEmpty()).map(Things::of).toList();
        return in.isEmpty() || in.stream().anyMatch(Things::isEmpty) ? null : new Try(in, makes, MakeNow::crafts);
    }

    private static Screen asked;
    private static boolean crafts;

    /** Whether the recipe library can lay a crafting recipe out on the screen. */
    private static boolean crafts(Screen s) {
        if (s != asked) {
            asked = s;
            crafts = s instanceof AbstractContainerScreen<?> c && RecipeBook.crafts(c);
        }
        return crafts;
    }
}
