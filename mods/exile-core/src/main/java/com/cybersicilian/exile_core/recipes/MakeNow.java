package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.recipes.page.Page;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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

    private static List<Try> tries = List.of();
    private static int edition = -1, at;
    private static Screen over;
    private static List<Thing> held;
    private static long heldAt;
    private static Map<String, Integer> carried = Map.of();
    private static Map<String, Thing> found = new LinkedHashMap<>();
    private static List<Thing> shown = List.of();

    private MakeNow() {}

    public static List<Thing> at(Screen screen) {
        if (edition != RecipeBook.edition()) {
            edition = RecipeBook.edition();
            tries = tries();
            over = null;
            carried = Map.of();
        }
        Map<String, Integer> now = carried(screen);
        if (screen != over || !now.equals(carried)) {
            if (screen != over) shown = List.of();
            over = screen;
            carried = now;
            found = new LinkedHashMap<>();
            at = 0;
        }
        if (at < tries.size()) {
            for (long until = Util.getNanos() + SLICE_NS; at < tries.size() && Util.getNanos() < until; at++) look(tries.get(at));
            if (at == tries.size() || found.size() > shown.size()) shown = List.copyOf(found.values());
        }
        return shown;
    }

    private static void look(Try t) {
        Thing out = t.out.first();
        if (found.containsKey(out.key()) || !enough(t.in) || !Known.knows(out) || !t.here.test(over)) return;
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

    private static List<Try> tries() {
        List<Try> out = new ArrayList<>();
        for (Page p : RecipeBook.pages()) {
            if (!p.plans()) continue;
            List<Things> in = p.inputs().stream().filter(i -> !i.isEmpty()).toList();
            Things makes = p.outputs().stream().filter(o -> !o.isEmpty()).findFirst().orElse(null);
            if (makes != null) out.add(new Try(in, makes, s -> p.byHand() || s instanceof AbstractContainerScreen<?> c && p.fill(c) != null));
        }
        Minecraft mc = Minecraft.getInstance();
        for (RecipeHolder<?> h : mc.level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            Things makes = Things.of(h.value().getResultItem(mc.level.registryAccess()));
            if (h.value().isSpecial() || makes.isEmpty() || RecipeBook.hidden(makes.first())) continue;
            List<Things> in = h.value().getIngredients().stream().filter(i -> !i.isEmpty()).map(Things::of).toList();
            if (!in.isEmpty() && in.stream().noneMatch(Things::isEmpty)) out.add(new Try(in, makes, MakeNow::crafts));
        }
        return out;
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
