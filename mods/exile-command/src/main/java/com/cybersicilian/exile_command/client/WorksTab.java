package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.BuildNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The town page's Works tab (docs/commissions.md): every building under way, and under each its bill of materials,
 * one line an item: how many the work still needs, how many the stores hold, and a mark. Green is covered; a gold
 * hammer-mark means the town's craftsfolk can make it from raw stock; red means bring it. The newest work is first,
 * so the outline just drawn is at the top. The table only reads: the bill is paid by filling the town's stores.
 */
public final class WorksTab {
    private static final int X_NAME = 14, X_NEED = 168, X_HAVE = 208, X_MARK = 248;
    private static final int HEAD = 0xFF2A2218, WORK = 0xFF3A2E1E, LINE = 0x30FFFFFF, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9A9A,
            GOLD = 0xFFFFD27F, GOOD = 0xFF55DD55, WARN = 0xFFFFB030, BAD = 0xFFFF6050;

    private static BuildNetwork.Works book = BuildNetwork.Works.NONE;
    /** The table's lines: a work, then its needs. */
    private static List<Line> lines = List.of();
    /** The outline's answer waiting to be shown as a toast and to open this tab. */
    private static BuildNetwork.Works news;

    /** A work's own line ({@code need} null) or one line of its bill. */
    private record Line(BuildNetwork.Row work, BuildNetwork.Need need) {}

    public static void received(BuildNetwork.Works msg) {
        if (!TacticalView.active) return;
        book = msg;
        List<Line> out = new ArrayList<>();
        for (BuildNetwork.Row r : msg.rows()) {
            out.add(new Line(r, null));
            for (BuildNetwork.Need n : r.needs()) out.add(new Line(r, n));
        }
        lines = out;
        if (!msg.note().isEmpty()) news = msg;
    }

    static void end() {
        book = BuildNetwork.Works.NONE;
        lines = List.of();
        news = null;
    }

    static void ask() {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(BuildNetwork.Outline.ask());
    }

    /** An outline's answer since the last call, as the line to toast; null when there is none. Opens nothing itself. */
    static Component takeNews() {
        BuildNetwork.Works n = news;
        news = null;
        if (n == null) return null;
        Component kind = n.kind().isEmpty() ? Component.empty() : Component.translatable("commission.exile_command.kind." + n.kind());
        Component trade = n.trade().isEmpty() ? Component.translatable("commission.exile_command.for_town")
                : Component.translatable("commission.exile_command.for_trade", Component.translatable("exile_commons.trade." + n.trade()));
        return Component.translatable("commission.exile_command." + n.note(), kind, trade);
    }

    /** Whether the waiting answer put a building on the ground, so its bill is worth showing. */
    static boolean raised() {
        return news != null && news.note().equals("raised");
    }

    int rows() {
        return lines.size();
    }

    void render(GuiGraphics g, Font font, int cx, int y, int w, int rowH, int scroll, int maxRows, int mouseX, int mouseY) {
        g.fill(cx, y, cx + w, y + rowH - 1, HEAD);
        g.drawString(font, Component.translatable("works.exile_command.col.item"), cx + 3, y + 4, GOLD);
        g.drawString(font, Component.translatable("works.exile_command.col.need"), cx + X_NEED, y + 4, GOLD);
        g.drawString(font, Component.translatable("works.exile_command.col.have"), cx + X_HAVE, y + 4, GOLD);
        String hands = Component.translatable("works.exile_command.craftsfolk", book.craftsfolk()).getString();
        g.drawString(font, hands, cx + w - 3 - font.width(hands), y + 4, book.craftsfolk() > 0 ? GOLD : WARN);
        if (lines.isEmpty()) {
            g.drawString(font, Component.translatable(book.town() ? "works.exile_command.none" : "town_page.exile_command.no_town"),
                    cx + 4, y + rowH + 4, DIM);
            return;
        }
        Component tip = null;
        int end = Math.min(lines.size(), scroll + maxRows);
        for (int i = scroll; i < end; i++) {
            Line l = lines.get(i);
            int ry = y + rowH * (i - scroll + 1);
            boolean hov = mouseX >= cx && mouseX < cx + w && mouseY >= ry && mouseY < ry + rowH;
            if (l.need() == null) {
                g.fill(cx, ry, cx + w, ry + rowH - 1, WORK);
                g.drawString(font, font.plainSubstrByWidth(name(l.work()).getString(), X_NEED - 8), cx + 3, ry + 4, GOLD);
                // Progress as a bar with its figure: how much of the building stands.
                int bx = cx + X_NEED, bw = w - X_NEED - 34;
                g.fill(bx, ry + 6, bx + bw, ry + 10, 0xFF1A1510);
                g.fill(bx, ry + 6, bx + bw * l.work().done() / 100, ry + 10, GOOD);
                g.drawString(font, l.work().done() + "%", cx + w - 30, ry + 4, TEXT);
                continue;
            }
            BuildNetwork.Need n = l.need();
            g.fill(cx, ry + rowH - 1, cx + w, ry + rowH, LINE);
            ItemStack stack = stack(n.item());
            if (!stack.isEmpty()) DefenceIcons.small(g, stack, cx + 3, ry + 4);
            boolean covered = n.have() >= n.need();
            g.drawString(font, font.plainSubstrByWidth(stack.isEmpty() ? n.item() : stack.getHoverName().getString(), X_NEED - X_NAME - 4),
                    cx + X_NAME, ry + 4, covered ? DIM : TEXT);
            g.drawString(font, Integer.toString(n.need()), cx + X_NEED, ry + 4, TEXT);
            g.drawString(font, Integer.toString(n.have()), cx + X_HAVE, ry + 4, covered ? GOOD : n.have() > 0 ? WARN : BAD);
            int mark = covered ? GOOD : n.makes() && book.craftsfolk() > 0 ? GOLD : BAD;
            g.fill(cx + X_MARK + 2, ry + 5, cx + X_MARK + 8, ry + 11, mark);
            if (hov) {
                tip = Component.translatable(covered ? "works.exile_command.covered" : !n.makes() ? "works.exile_command.bring"
                        : book.craftsfolk() > 0 ? "works.exile_command.made" : "works.exile_command.no_craftsfolk", n.need() - n.have());
            }
        }
        if (tip != null) g.renderTooltip(font, tip, mouseX, mouseY);
    }

    /** A work's name: its commissioned kind, else its blueprint's. */
    private static Component name(BuildNetwork.Row r) {
        if (!r.kind().isEmpty()) return Component.translatable("commission.exile_command.kind." + r.kind());
        ResourceLocation rl = ResourceLocation.tryParse(r.blueprint());
        return rl == null ? Component.literal(r.blueprint())
                : Component.translatable("blueprint." + rl.getNamespace() + "." + rl.getPath().replace('/', '.'));
    }

    private static ItemStack stack(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl) ? new ItemStack(BuiltInRegistries.ITEM.get(rl)) : ItemStack.EMPTY;
    }
}
