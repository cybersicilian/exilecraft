package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.hints.client.HowToKey;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.cybersicilian.exile_core.process.Process;
import com.cybersicilian.exile_core.process.client.Processes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * The Processes page (Craft chapter; Ian, 2026-12-06: "I don't know what block does what, how to do anything, if I have
 * all the processes, what the steps are or the goals are"). On the left every process in the registry
 * (docs/process-registry.md), by act, ticked once its how-to card has been met; searchable, filtered by family or by met. On
 * the right the one picked: its goal, what goes in and comes out, where it is worked, its steps, and what it feeds.
 * A process with a Ponder scene is marked ▶ and can be watched from here (#2631; filter "with a scene").
 */
final class ProcessesPage {
    private static final Map<String, ItemLike> FAMILIES = new LinkedHashMap<>();
    private static final int TICK = 0xFF4A7A2A, ROW = 11, ICON = 17;

    static {
        FAMILIES.put("hand", Items.FLINT);
        FAMILIES.put("metal", Items.IRON_INGOT);
        FAMILIES.put("food", Items.BREAD);
        FAMILIES.put("science", Items.GLASS_BOTTLE);
        FAMILIES.put("storage", Items.CHEST);
        FAMILIES.put("land", Items.WHEAT_SEEDS);
        FAMILIES.put("power", Items.REDSTONE);
        FAMILIES.put("town", Items.GOLD_NUGGET);
        FAMILIES.put("looks", Items.WHITE_WOOL);
    }

    private String selected;
    final ListSearch<Process> search = new ListSearch<>(p -> p.name().getString() + " " + p.goal().getString() + " " + p.family() + " " + p.skill());

    void draw(LedgerCtx c) {
        List<Process> all = Processes.all();
        Set<String> met = met(c.view());
        int x = c.lx();
        c.header(tr("tab.processes"), x);
        long seen = all.stream().filter(p -> met.contains(p.hint())).count();
        c.right(tr("processes.met", seen, all.size()).getString(), x + w(), c.top() + 3, FADED);
        if (all.isEmpty()) {
            c.wrap(tr("processes.empty"), x, c.top() + 20, FADED);
            return;
        }
        List<Filter<Process>> filters = new ArrayList<>();
        FAMILIES.forEach((id, icon) -> filters.add(new Filter<>("family", id, icon, tr("processes.family." + id), p -> p.family().equals(id))));
        filters.add(new Filter<>("met", "met", Items.WRITABLE_BOOK, tr("processes.met_only"), p -> met.contains(p.hint())));
        filters.add(new Filter<>("met", "unmet", Items.BOOK, tr("processes.unmet_only"), p -> !met.contains(p.hint())));
        filters.add(new Filter<>("scene", "scene", Items.SPYGLASS, tr("processes.with_scene"), p -> HowToKey.hasScene(p.id())));
        int y = search.draw(c.g(), c.font(), x, c.top() + 16, w(), all, filters, c.hot());
        List<Process> kept = search.kept();
        Process open = all.stream().filter(p -> p.id().equals(selected)).findFirst().orElse(kept.isEmpty() ? all.get(0) : kept.get(0));
        int rows = Math.max(1, (c.bottom() - 11 - y) / ROW), from = search.scroll().from(kept.size(), rows, x, y, w(), c.bottom() - y);
        for (int i = from; i < Math.min(kept.size(), from + rows); i++) {
            Process p = kept.get(i);
            boolean ticked = met.contains(p.hint());
            c.g().drawString(c.font(), ticked ? "✔" : "·", x, y, ticked ? TICK : FADED, false);
            String name = c.font().plainSubstrByWidth(p.name().getString(), w() - 40);
            c.g().drawString(c.font(), name, x + 9, y, p == open ? GOLD : ticked ? INK : FADED, false);
            if (HowToKey.hasScene(p.id())) c.g().drawString(c.font(), "▶", x + 11 + c.font().width(name), y, RED_INK, false);
            c.right(tr("processes.act", p.act()).getString(), x + w(), y, FADED);
            c.hot().add(x, y - 1, w(), 10, () -> selected = p.id(), List.of(p.name(), p.goal()));
            y += ROW;
        }
        search.scroll().arrows(c.g(), c.font(), x, c.bottom() - 9, rows, c.hot());
        detail(c, open, met.contains(open.hint()), all);
    }

    private void detail(LedgerCtx c, Process p, boolean seen, List<Process> all) {
        int x = c.rx(), y = c.top();
        c.header(p.name(), x);
        y += 18;
        Component where = tr("processes.act", p.act());
        if (!p.skill().isEmpty()) where = where.copy().append(" · ").append(p.skillName());
        c.text(where, x, y, FADED);
        y += 12;
        y = c.wrap(p.goal(), x, y, INK) + 4;
        y = icons(c, x, y, p);
        c.text(tr("processes.steps"), x, y, GOLD);
        y += 11;
        for (int n = 1; n <= p.steps() && y < c.bottom() - 30; n++) {
            c.text(Component.literal(n + "."), x, y, GOLD);
            y = LedgerInk.wrap(c.g(), c.font(), p.step(n), x + 12, y, w() - 12, INK) + 2;
        }
        y += 4;
        List<Process> feeds = all.stream().filter(q -> p.feeds().contains(q.id())).toList();
        if (!feeds.isEmpty() && y < c.bottom() - 22) {
            c.text(tr("processes.feeds"), x, y, FADED);
            int fx = x + c.font().width(tr("processes.feeds")) + 4;
            for (Process q : feeds) {
                String name = q.name().getString();
                if (fx + c.font().width(name) > x + w()) break;
                c.g().drawString(c.font(), name, fx, y, RED_INK, false);
                c.hot().add(fx, y - 1, c.font().width(name), 10, () -> selected = q.id(), List.of(q.goal()));
                fx += c.font().width(name) + 6;
            }
            y += 12;
        }
        if (HowToKey.hasScene(p.id()) && y < c.bottom() - 32) {   // its Ponder scene (#2631)
            Component watch = tr("processes.watch");
            c.g().drawString(c.font(), "▶ " + watch.getString(), x, y, RED_INK, false);
            c.hot().add(x, y - 1, c.font().width("▶ " + watch.getString()), 10, () -> HowToKey.openScene(p.id()),
                    List.of(watch, tr("processes.watch_tip")));
            y += 12;
        }
        c.wrap(seen ? tr("processes.seen") : tr("processes.unseen"), x, Math.max(y, c.bottom() - 20), seen ? TICK : FADED);
    }

    /** What goes in, an arrow, what comes out; then the blocks it is worked at. */
    private static int icons(LedgerCtx c, int x, int y, Process p) {
        List<ItemStack> in = stacks(p.in()), out = stacks(p.out()), at = blocks(p);
        int ix = x;
        if (!in.isEmpty() || !out.isEmpty()) {
            for (ItemStack s : in) ix = icon(c, s, ix, y);
            c.g().drawString(c.font(), "→", ix + 1, y + 4, GOLD, false);
            ix += 10;
            for (ItemStack s : out) ix = icon(c, s, ix, y);
            y += ICON + 2;
        }
        if (!at.isEmpty()) {
            c.text(tr("processes.at"), x, y + 4, FADED);
            ix = x + c.font().width(tr("processes.at")) + 4;
            for (ItemStack s : at) if (ix + 16 <= x + w()) ix = icon(c, s, ix, y);
            y += ICON + 2;
        }
        return y + 2;
    }

    private static int icon(LedgerCtx c, ItemStack s, int x, int y) {
        c.g().renderItem(s, x, y);
        c.hot().add(x, y, 16, 16, LedgerRecipes.making(s), List.of(s.getHoverName(), LedgerRecipes.makingTip()));
        return x + ICON;
    }

    private static List<ItemStack> stacks(List<String> ids) {
        List<ItemStack> out = new ArrayList<>();
        for (String id : ids) Processes.icon(id).ifPresent(out::add);
        return out;
    }

    /** The plain block ids it is worked at, as items (globs and tags are left to the card). */
    private static List<ItemStack> blocks(Process p) {
        List<ItemStack> out = new ArrayList<>();
        for (String id : p.blocks()) {
            if (id.startsWith("#") || id.contains("*")) continue;
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) continue;
            BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).filter(s -> !s.isEmpty()).ifPresent(out::add);
        }
        return out;
    }

    /** The card text keys this character has met: the Diary's notes. */
    private static Set<String> met(LedgerView view) {
        return view == null ? Set.of() : view.notes().stream().map(LedgerNotes.Note::key).collect(Collectors.toSet());
    }
}
