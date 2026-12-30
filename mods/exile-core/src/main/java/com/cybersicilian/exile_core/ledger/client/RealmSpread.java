package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ledger.RealmPage;
import com.cybersicilian.exile_core.ledger.RealmPage.Icon;
import com.cybersicilian.exile_core.ledger.RealmPage.Row;
import com.cybersicilian.exile_core.ledger.RealmPage.Section;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The two leaves scroll independently. Each section stays reachable even after a long list of claims. */
final class RealmSpread {
    private static final int ROW = 17;
    private static final List<Section> LEFT = List.of(Section.COUNCIL, Section.HOUSE, Section.TITLES);
    private static final List<Section> RIGHT = List.of(Section.PLOTS, Section.CLAIMS, Section.PACTS, Section.GRUDGES);
    private final ListScroll left = new ListScroll(), right = new ListScroll();
    private String house = "";
    private int capacity = 1;
    private record Line(Section section, Row row) {}

    void draw(LedgerCtx c) {
        RealmPage page = RealmPage.latest;
        if (!house.equals(page.house())) {
            house = page.house();
            left.home();
            right.home();
        }
        c.header(Component.literal(c.font().plainSubstrByWidth(house, w())), c.lx());
        c.header(tr("realm.dealings"), c.rx());
        capacity = Math.max(1, (c.bottom() - c.top() - 34) / ROW);
        column(c, page, LEFT, left, c.lx());
        column(c, page, RIGHT, right, c.rx());
    }

    boolean scroll(double mx, double my, double dy) {
        return left.scrolled(mx, my, dy) || right.scrolled(mx, my, dy);
    }

    boolean key(int key) {
        int stride = switch (key) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP -> -capacity;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN -> capacity;
            default -> 0;
        };
        if (stride == 0) return false;
        left.page(stride);
        right.page(stride);
        return true;
    }

    private void column(LedgerCtx c, RealmPage page, List<Section> sections, ListScroll scroll, int x) {
        List<Line> all = new ArrayList<>();
        for (Section section : sections) {
            List<Row> rows = page.of(section);
            if (rows.isEmpty()) continue;
            all.add(new Line(section, null));
            for (Row row : rows) all.add(new Line(section, row));
        }
        int top = c.top() + 20;
        int start = scroll.from(all.size(), capacity, x, top, w(), c.bottom() - top);
        if (all.isEmpty()) {
            c.wrap(tr("realm.none"), x, top, FADED);
            return;
        }
        int end = Math.min(start + capacity, all.size());
        for (int i = start; i < end; i++) {
            Line line = all.get(i);
            int y = top + (i - start) * ROW;
            if (line.row != null) row(c, line.row, x, y);
            else if (line.section == Section.COUNCIL) {
                c.text(Component.translatableWithFallback("exile_core.ledger.realm.council", "Council"), x, y + 4, FADED);
            } else {
                String key = "realm." + line.section.name().toLowerCase(Locale.ROOT);
                c.text(tr(key), x, y + 4, FADED);
                c.hot().add(x, y, w(), ROW - 1, null, List.of(tr(key + ".tip")));
            }
        }
        if (all.size() > capacity) {
            int foot = c.bottom() - 11;
            scroll.arrows(c.g(), c.font(), x, foot, capacity, c.hot());
            c.right((start + 1) + "–" + end + "/" + all.size(), x + w(), foot, FADED);
        }
    }

    private static void row(LedgerCtx c, Row r, int x, int y) {
        c.g().renderItem(icon(r.icon()), x, y);
        int figure = r.figure().isEmpty() ? 0 : c.font().width(r.figure()) + 6;
        String name = c.font().plainSubstrByWidth(r.name(), w() - 20 - figure);
        c.text(Component.literal(name), x + 20, y + 4, r.icon() == Icon.SIGN ? RED_INK : INK);
        boolean ill = r.icon() == Icon.GRUDGE || r.icon() == Icon.HELD_AGAINST;
        if (figure > 0) c.right(r.figure(), x + w(), y + 4, ill ? RED_INK : GOLD);
        List<Component> tip = new ArrayList<>(List.of(Component.literal(r.name())));
        if (!r.detail().isEmpty()) tip.add(Component.literal(r.detail()));
        c.hot().add(x, y, w(), ROW - 1, null, tip);
    }

    /** Each mark as a thing the hand knows: gold for rank, a map for a claim, a book for a pact, a blade for a grudge. */
    private static ItemStack icon(Icon i) {
        return new ItemStack(switch (i) {
            case LEADER -> Items.GOLDEN_HELMET;
            case MEMBER -> Items.PLAYER_HEAD;
            case KIN -> Items.LEAD;
            case BARONY -> Items.GOLD_NUGGET;
            case DUCHY -> Items.GOLD_INGOT;
            case KINGDOM -> Items.GOLD_BLOCK;
            case CLAIM -> Items.MAP;
            case FORGED -> Items.PAPER;
            case PACT -> Items.WRITTEN_BOOK;
            case GRUDGE -> Items.IRON_SWORD;
            case HELD_AGAINST -> Items.ARROW;
            case SIGN -> Items.SPYGLASS;
            case SCHEME -> Items.INK_SAC;
            case TABLE -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("handcrafted", "oak_desk")).orElse(Items.MAP);
        });
    }
}
