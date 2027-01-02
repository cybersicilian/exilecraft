package com.cybersicilian.exile_core.recipes;

import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.recipes.page.Page;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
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
 * What can be made with supplies in reach: with bare hands, or on the screen the Ledger was opened over. Worked out a
 * little each frame, revisiting recipes affected by inventory changes. Client side.
 */
public final class MakeNow {
    private static final long SLICE_NS = 2_000_000;
    private static final long HELD_MS = 1000;

    /** Something to try: whether available supplies make it, and what it makes. */
    private record Try(List<Things> in, Things out, Predicate<Screen> here, boolean dynamicFill) {}

    private static List<Try> tries = new ArrayList<>();
    private static Iterator<Try> preparing;
    private static ClientLevel level;
    private static int at;
    private static Screen over;
    private static List<Thing> held;
    private static long heldAt;
    private static Map<String, Integer> carried = Map.of();
    private static Map<String, Integer> local = Map.of();
    private static final Map<Integer, Thing> found = new TreeMap<>();
    private static RecipeInputs inputs = new RecipeInputs();
    private static DiscoveryIndex waiting = new DiscoveryIndex();
    private static List<Thing> shown = List.of();

    private MakeNow() {}

    /** Release only candidates waiting for a newly discovered output. */
    static void discovered(List<String> ids) {
        waiting.release(ids);
        held = null;
    }

    private static void resetMatches() {
        found.clear();
        inputs = new RecipeInputs();
        waiting = new DiscoveryIndex();
    }

    /** Recheck all candidates on a full snapshot, even when the inventory is unchanged. */
    static void discoveryChanged() {
        resetMatches();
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
        carried = local = Map.of();
        resetMatches();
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
        var before = local;
        local = carried(screen);
        Map<String, Integer> now = new HashMap<>(local);
        NearbyPanel.supplies().forEach((id, count) -> now.merge(id.toString(),
                (int) Math.min(Integer.MAX_VALUE / 4, count), Integer::sum));
        if (screen != over) {
            shown = List.of();
            over = screen;
            resetMatches();
            at = 0;
        } else {
            if (!now.equals(carried)) inputs.changed(carried, now);
            if (!before.equals(local)) inputs.changed(before, local);
        }
        carried = now;
        if (first || waiting.pending() || inputs.pending() || at < tries.size() || preparing != null) {
            boolean changed = false;
            if (first) preparing = candidates(level).iterator();
            while (Util.getNanos() < until) {
                if (waiting.pending()) {
                    changed |= look(waiting.poll(), true);
                } else if (inputs.pending()) {
                    changed |= look(inputs.poll(), false);
                } else if (at < tries.size()) {
                    changed |= look(at++, true);
                } else if (preparing != null && preparing.hasNext()) {
                    Try next = preparing.next();
                    if (next != null) tries.add(next);
                } else {
                    preparing = null;
                    break;
                }
            }
            if (changed) {
                var unique = new LinkedHashMap<String, Thing>();
                found.values().forEach(t -> unique.putIfAbsent(t.key(), t));
                shown = List.copyOf(unique.values());
            }
        }
        return shown;
    }

    private static boolean look(int index, boolean first) {
        Try t = tries.get(index);
        Thing out = t.out.first();
        if (first) {
            if (!Known.knows(out)) { waiting.defer(out.family(), index); return false; }
            if ((t.dynamicFill && over instanceof AbstractContainerScreen<?>) || t.in.stream().mapToInt(i -> i.options().size()).sum() > 32)
                inputs.broad(index);
            else for (Things ingredient : t.in)
                for (Thing option : ingredient.options()) inputs.uses(index, option.key());
        }
        if (!enough(t.in, t.dynamicFill ? local : carried) || !Known.visible(out) || !t.here.test(over)) return found.remove(index) != null;
        return found.putIfAbsent(index, out.times(1)) == null;
    }

    private static boolean enough(List<Things> in, Map<String, Integer> available) {
        if (in.stream().anyMatch(i -> i.options().stream().noneMatch(o -> available.getOrDefault(o.key(), 0) >= i.amount()))) return false;
        // Flexible hand ingredients must leave enough stock for exact cells.
        if (in.size() > 1 && in.stream().allMatch(i -> i.amount() == 1)
                && in.stream().anyMatch(i -> i.options().size() > 1)) {
            var keys = in.stream().flatMap(i -> i.options().stream()).map(Thing::key)
                    .filter(available::containsKey).distinct().toList();
            int[] counts = keys.stream().mapToInt(available::get).toArray();
            return com.cybersicilian.exile.rules.station.Bill.pick(in.size(), counts, (unit, item) ->
                    in.get(unit).options().stream().anyMatch(o -> o.key().equals(keys.get(item)))) != null;
        }
        Map<String, Integer> left = new HashMap<>();
        for (Things i : in) {
            Thing use = i.options().stream().filter(o -> left.getOrDefault(o.key(), available.getOrDefault(o.key(), 0)) >= i.amount()).findFirst().orElse(null);
            if (use == null) return false;
            left.put(use.key(), left.getOrDefault(use.key(), available.getOrDefault(use.key(), 0)) - (int) i.amount());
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
                screen -> page.byHand() || screen instanceof AbstractContainerScreen<?> c && page.fill(c) != null, !page.byHand());
    }

    private static Try craftingCandidate(ClientLevel from, RecipeHolder<?> holder) {
        var recipe = holder.value();
        Things makes = Things.of(recipe.getResultItem(from.registryAccess()));
        if (recipe.isSpecial() || makes.isEmpty() || RecipeBook.hidden(makes.first())) return null;
        List<Things> in = recipe.getIngredients().stream().filter(i -> !i.isEmpty()).map(Things::of).toList();
        return in.isEmpty() || in.stream().anyMatch(Things::isEmpty) ? null : new Try(in, makes, MakeNow::crafts, false);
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
