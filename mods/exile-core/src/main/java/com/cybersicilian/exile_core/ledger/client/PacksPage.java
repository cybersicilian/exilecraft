package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * Resource packs on a Ledger spread: the left page lists the packs in use, the one that wins at the top, each ticked in
 * ink, with a pencilled caret to raise it over the one above; the right page is the shelf, the packs not in use. A click
 * moves a pack from one page to the other. The packs the game needs are written faded and stay put. The change goes in
 * (one resource reload) when the page is turned or the book closes, or at once from the red "Put them in now" line, as
 * vanilla's pack screen does on Done ({@code OptionsScreen.applyPacks}).
 */
final class PacksPage {
    private static final int ROW = 11;
    /** The packs in use as the page has them, lowest first (the repository's order); null until the page is drawn. */
    private List<String> order;

    void draw(LedgerCtx c) {
        PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
        if (order == null) order = new ArrayList<>(repo.getSelectedIds());
        int w = LedgerCtx.w();

        c.header(tr("settings.packs_on"), c.lx());
        int y = c.top() + 21;
        List<Pack> on = order.stream().map(repo::getPack).filter(Objects::nonNull).filter(p -> !p.isHidden()).toList().reversed();
        for (int i = 0; i < on.size() && y + ROW <= c.bottom() - 24; i++, y += ROW) {
            Pack p = on.get(i), above = i > 0 ? on.get(i - 1) : null;
            boolean raise = above != null && movable(p) && movable(above);
            row(c, p, c.lx(), y, w - (raise ? 9 : 0), true, p.isRequired() ? null : () -> order.remove(p.getId()));
            if (raise) caret(c, c.lx() + w - 6, y, () -> swap(p, above));
        }
        int fy = c.bottom() - 19;
        if (dirty(repo)) link(c, c.lx(), fy, tr("settings.packs_apply"), tr("settings.packs_apply.tip"), this::apply);
        link(c, c.lx(), fy + 11, tr("settings.link.pack_folder"), tr("settings.link.pack_folder.tip"),
                () -> Util.getPlatform().openFile(Minecraft.getInstance().getResourcePackDirectory().toFile()));

        c.header(tr("settings.packs_shelf"), c.rx());
        y = c.top() + 21;
        List<Pack> shelf = repo.getAvailablePacks().stream().filter(p -> !p.isHidden() && !order.contains(p.getId()))
                .sorted(Comparator.comparing(p -> p.getTitle().getString())).toList();
        if (shelf.isEmpty()) c.text(tr("settings.packs_shelf_empty"), c.rx(), y, FADED);
        for (int i = 0; i < shelf.size() && y + ROW <= c.bottom() + 2; i++, y += ROW) {
            Pack p = shelf.get(i);
            row(c, p, c.rx(), y, w, false, () -> put(p));
        }
    }

    private static boolean movable(Pack p) { return !p.isFixedPosition(); }

    /** One pack: a box, ticked when in use, and its name; red when it was made for another version. */
    private static void row(LedgerCtx c, Pack p, int x, int y, int w, boolean ticked, Runnable click) {
        GuiGraphics g = c.g();
        boolean hover = click != null && c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y - 1 && c.mouseY() < y + ROW - 1;
        boolean fits = p.getCompatibility().isCompatible();
        int ink = click == null ? FADED : hover ? GOLD : INK;
        g.fill(x, y, x + 7, y + 7, ink);
        g.fill(x + 1, y + 1, x + 6, y + 6, PAPER);
        if (ticked) for (int i = 0; i < 5; i++) {   // a pen tick
            int ty = i < 2 ? y + 3 + i : y + 4 - (i - 2) * 2;
            g.fill(x + 1 + i, ty, x + 2 + i, ty + 2, click == null ? FADED : RED_INK);
        }
        String name = c.font().plainSubstrByWidth(p.getTitle().getString(), w - 11);
        c.text(Component.literal(name), x + 10, y, fits ? ink : RED_INK);
        List<Component> tip = new ArrayList<>(List.of(p.getTitle(), p.getDescription().copy().withStyle(ChatFormatting.GRAY)));
        if (!fits) tip.add(p.getCompatibility().getDescription().copy().withStyle(ChatFormatting.RED));
        c.hot().add(x, y - 1, w, ROW - 1, click, tip);
    }

    /** A pencilled caret: raise this pack over the one above. */
    private static void caret(LedgerCtx c, int x, int y, Runnable click) {
        boolean hover = c.mouseX() >= x - 1 && c.mouseX() < x + 6 && c.mouseY() >= y - 1 && c.mouseY() < y + 9;
        int col = hover ? GOLD : FADED;
        for (int i = 0; i < 3; i++) c.g().fill(x + 2 - i, y + 2 + i, x + 3 + i, y + 3 + i, col);
        c.g().fill(x + 2, y + 4, x + 3, y + 8, col);
        c.hot().add(x - 1, y - 1, 7, 10, click, List.of(tr("settings.packs_raise")));
    }

    private static void link(LedgerCtx c, int x, int y, Component text, Component tip, Runnable act) {
        int w = c.font().width(text);
        boolean hover = c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y - 1 && c.mouseY() < y + 9;
        c.text(text, x, y, hover ? GOLD : RED_INK);
        c.hot().add(x, y - 1, w, 10, act, List.of(tip));
    }

    /** Puts a pack from the shelf in use, where its own position puts it (on top, under any pinned there). */
    private void put(Pack p) {
        PackRepository repo = Minecraft.getInstance().getResourcePackRepository();
        List<Pack> packs = new ArrayList<>(order.stream().map(repo::getPack).filter(Objects::nonNull).toList());
        p.getDefaultPosition().insert(packs, p, Pack::selectionConfig, false);
        order = new ArrayList<>(packs.stream().map(Pack::getId).toList());
    }

    private void swap(Pack up, Pack over) {
        int a = order.indexOf(up.getId()), b = order.indexOf(over.getId());
        if (a < 0 || b < 0) return;
        order.set(a, over.getId());
        order.set(b, up.getId());
    }

    private boolean dirty(PackRepository repo) { return order != null && !order.equals(List.copyOf(repo.getSelectedIds())); }

    /** Puts the page's packs in (a resource reload) if they changed; the page reads them afresh either way. */
    void apply() {
        Minecraft mc = Minecraft.getInstance();
        PackRepository repo = mc.getResourcePackRepository();
        if (dirty(repo)) {
            repo.setSelected(order);
            mc.options.updateResourcePacks(repo);
        }
        order = null;
    }
}
