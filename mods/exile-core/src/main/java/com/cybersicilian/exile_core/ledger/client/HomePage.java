package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's Home spread: the house drawn top-down like a surveyor's sketch on the left (each room in its wash, what
 * it lacks sketched struck through at its middle, the bed and front doors marked), and on the right the rooms with
 * their hearth marks and the home's multiplier. Clicking a room disputes what the judge called it.
 */
final class HomePage {
    /** Ink washes per room kind, muted to sit on parchment. */
    private static final Map<String, Integer> WASH = Map.ofEntries(
            Map.entry("bedroom", 0xFFCBB7CB), Map.entry("kitchen", 0xFFE2B98E), Map.entry("tavern", 0xFFD9A676),
            Map.entry("workshop", 0xFFB7B9BB), Map.entry("farmhouse", 0xFFBFCF92), Map.entry("storehouse", 0xFFCDB58E),
            Map.entry("shop", 0xFFE2CF82), Map.entry("study", 0xFFA6BBCF), Map.entry("shrine", 0xFFBFCDE2),
            Map.entry("clinic", 0xFFCFE2D3), Map.entry("guardhouse", 0xFFC79A96), Map.entry("town_hall", 0xFFDBC596),
            Map.entry("grave", 0xFFADADA5), Map.entry("tomb", 0xFFA3A39B));

    /** What each lack looks like on the plan: a small sketch of the thing, struck through in red ink. */
    private static final Map<String, Item> LACK = Map.of(
            "no_light", Items.TORCH, "no_door", Items.OAK_DOOR, "too_low", Items.LADDER,
            "too_small", Items.OAK_PLANKS, "too_big", Items.STONE_BRICKS, "not_enclosed", Items.GLASS_PANE);

    private static final int ROW_H = 11;

    private HomePage() {}

    private static int pack(int x, int z) { return (x << 16) | (z & 0xffff); }

    private static Component roomName(String type) {
        return Component.translatableWithFallback("exile_core.room." + type,
                type.isEmpty() ? "?" : Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' '));
    }

    static void draw(LedgerCtx c) {
        LedgerView.Home h = c.view().home();
        int rowTop = c.top() + 20;
        int hover = -1;
        if (c.mouseX() >= c.rx() && c.mouseX() < c.rx() + w() && c.mouseY() >= rowTop) {
            int i = (c.mouseY() - rowTop) / ROW_H;
            if (i >= 0 && i < h.rooms().size()) hover = i;
        }
        int x = c.lx(), y = c.top() + 20;
        c.header(tr("home_title"), x);
        here(c, h.here(), x, c.bottom() - 10);
        if (!h.found() || h.width() <= 0 || h.depth() <= 0) empty(c, h, x, y);
        else hover = plan(c, h, x, y, c.bottom() - y - 18, hover);
        rooms(c, h, rowTop, hover);
    }

    /** An empty plot: a dashed outline, a bed and a door sketched in, and one line in the margin. */
    private static void empty(LedgerCtx c, LedgerView.Home h, int x, int y) {
        GuiGraphics g = c.g();
        int bx = x + 24, by = y + 18, bw = w() - 48, bh = 70;
        for (int i = 0; i < bw; i += 4) { g.fill(bx + i, by, bx + i + 2, by + 1, FADED); g.fill(bx + i, by + bh, bx + i + 2, by + bh + 1, FADED); }
        for (int i = 0; i < bh; i += 4) { g.fill(bx, by + i, bx + 1, by + i + 2, FADED); g.fill(bx + bw, by + i, bx + bw + 1, by + i + 2, FADED); }
        g.renderItem(new ItemStack(Items.RED_BED), bx + 8, by + 8);
        g.renderItem(new ItemStack(Items.OAK_DOOR), bx + bw / 2 - 8, by + bh - 8);
        if (h.present()) sketch(g, Items.GLASS_PANE, bx + bw - 14, by + 6, true);
        c.wrap(tr(h.present() ? "home_draughty" : "home_none"), x, by + bh + 10, FADED);
    }

    /** The plan of the house; returns the room under the mouse (from the plan or the list). */
    private static int plan(LedgerCtx c, LedgerView.Home h, int x, int y, int areaH, int hover) {
        GuiGraphics g = c.g();
        int cell = Math.max(1, Math.min(8, Math.min(w() / h.width(), areaH / h.depth())));
        int ox = x + (w() - cell * h.width()) / 2, oy = y + (areaH - cell * h.depth()) / 2;
        Map<Integer, Integer> owner = new HashMap<>();
        for (int i = 0; i < h.rooms().size(); i++) for (int p : h.rooms().get(i).plan()) owner.putIfAbsent(p, i);
        if (c.mouseX() >= ox && c.mouseY() >= oy && c.mouseX() < ox + cell * h.width() && c.mouseY() < oy + cell * h.depth()) {
            Integer o = owner.get(pack((c.mouseX() - ox) / cell, (c.mouseY() - oy) / cell));
            if (o != null) hover = o;
        }
        for (Map.Entry<Integer, Integer> e : owner.entrySet()) {
            int cx = e.getKey() >> 16, cz = (short) (int) e.getKey();
            int wash = WASH.getOrDefault(h.rooms().get(e.getValue()).type(), PAPER_SHADE);
            if (e.getValue() == hover) wash = darker(wash);
            int px = ox + cx * cell, py = oy + cz * cell;
            g.fill(px, py, px + cell, py + cell, wash);
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Integer n = owner.get(pack(cx + d[0], cz + d[1]));
                if (n != null && n.equals(e.getValue())) continue;
                int colour = n == null ? INK : FADED;
                if (d[0] == 1) g.fill(px + cell - 1, py, px + cell, py + cell, colour);
                if (d[0] == -1) g.fill(px, py, px + 1, py + cell, colour);
                if (d[1] == 1) g.fill(px, py + cell - 1, px + cell, py + cell, colour);
                if (d[1] == -1) g.fill(px, py, px + cell, py + 1, colour);
            }
        }
        for (int d : h.frontDoors()) {   // front doors: a brass gap in the outer wall
            int px = ox + (d >> 16) * cell, py = oy + ((short) d) * cell;
            g.fill(px, py, px + cell, py + cell, BRASS);
        }
        if (h.bed() >= 0) {
            int px = ox + (h.bed() >> 16) * cell, py = oy + ((short) h.bed()) * cell;
            g.fill(px, py, px + cell, py + cell, 0xFFA83030);
            g.fill(px, py, px + cell, py + Math.max(1, cell / 3), 0xFFF0E8D8);   // the pillow
        }
        for (LedgerView.HomeRoom r : h.rooms()) {   // what each room lacks, sketched at its middle
            if (r.problems().isEmpty() || r.plan().length == 0) continue;
            long sx = 0, sz = 0;
            for (int p : r.plan()) { sx += p >> 16; sz += (short) p; }
            int mx = ox + (int) (sx * cell / r.plan().length), mz = oy + (int) (sz * cell / r.plan().length);
            int gx = mx - 4 * r.problems().size();
            for (String p : r.problems()) {
                Item item = LACK.get(p);
                if (item != null) sketch(g, item, gx, mz - 4, true);
                gx += 9;
            }
        }
        if (hover >= 0) c.hot().add(c.mouseX(), c.mouseY(), 1, 1, null, roomTip(h.rooms().get(hover)));
        return hover;
    }

    /** The right page: the rooms, each with its hearth marks, and the home's part of the reckoning. */
    private static void rooms(LedgerCtx c, LedgerView.Home h, int rowTop, int hover) {
        GuiGraphics g = c.g();
        int x = c.rx(), y = rowTop;
        c.header(tr("rooms_title"), x);
        for (int i = 0; i < h.rooms().size() && y < c.bottom() - 30; i++) {
            LedgerView.HomeRoom r = h.rooms().get(i);
            boolean pending = r.source().equals("pending");
            int nx = x;
            if (r.source().equals("judge")) {   // named by the judge: a small blue seal
                g.fill(x, y + 2, x + 4, y + 6, RESONANT);
                nx += 6;
            }
            MutableComponent name = roomName(r.type()).copy();
            if (pending) name = name.append("…").withStyle(ChatFormatting.ITALIC);
            g.drawString(c.font(), c.font().substrByWidth(name, w() - 44 - (nx - x)).getString(), nx, y,
                    i == hover ? RED_INK : pending ? FADED : INK, false);
            if (r.bed()) g.fill(x + w() - 40, y + 2, x + w() - 36, y + 6, 0xFFA83030);
            for (int k = 0; k < 5; k++) {   // hearth marks, 0 to 5
                int px = x + w() - 32 + k * 6;
                g.fill(px, y + 1, px + 5, y + 6, k < r.tier() ? GOLD : PAPER_EDGE);
                if (k < r.tier()) g.fill(px + 1, y + 1, px + 4, y + 2, 0xFFE8C860);
            }
            if (!r.problems().isEmpty()) g.fill(x + w() - 46, y + 3, x + w() - 44, y + 5, RED_INK);
            final int index = i;
            c.hot().add(x, y - 1, w(), ROW_H, pending ? null : () -> {
                c.send().accept(Ledger.Action.CONTEST_ROOM, Integer.toString(index));
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 1f));
            }, roomTip(r));
            y += ROW_H;
        }
        y = c.bottom() - 12;
        g.fill(x, y, x + w(), y + 1, INK);
        y += 3;
        c.text(tr("home", String.format(Locale.ROOT, "%.1f", h.score())), x, y, INK);
        c.right(h.rested() ? mult(h.multiplier()) : tr("unrested").getString(), x + w(), y, h.rested() ? RESONANT : INK);
        c.hot().add(x, y - 1, w(), 10, null, h.rested() ? List.of(tr("home_tip")) : List.of(tr("home_tip"), tr("unrested_tip")));
    }

    /** The climate where you stood when the book opened (#807): the bee meter's reading, from the one climate source. */
    private static void here(LedgerCtx c, LedgerView.Here here, int x, int y) {
        if (!here.read()) return;
        c.text(tr("here", String.format(Locale.ROOT, "%.0f", here.tempC()), String.format(Locale.ROOT, "%.0f", here.humidity() * 100)), x, y, FADED);
        List<Component> tip = new ArrayList<>();
        tip.add(tr(here.indoors() ? "here_indoors" : "here_outdoors", tr("warmth." + here.warmth().id()), tr("wetness." + here.wetness().id())));
        if (!here.beeTemperature().isEmpty()) {
            tip.add(tr("here_bees", Component.translatable(here.beeTemperature()), Component.translatable(here.beeHumidity()))
                    .copy().withStyle(ChatFormatting.GOLD));
        }
        c.hot().add(x, y - 1, w(), 10, null, tip);
    }

    private static List<Component> roomTip(LedgerView.HomeRoom r) {
        List<Component> tip = new ArrayList<>();
        tip.add(roomName(r.type()));
        for (String p : r.problems()) tip.add(tr("lack." + p).copy().withStyle(ChatFormatting.RED));
        String[] b = r.bands();
        if (b.length == 3) tip.add(tr("room_climate", tr("warmth." + b[0]), tr("wetness." + b[1]), tr("keeps." + b[2]))
                .copy().withStyle(ChatFormatting.DARK_AQUA));
        if (r.source().equals("judge")) tip.add(tr("room_judged").copy().withStyle(ChatFormatting.BLUE));
        if (r.source().equals("pending")) tip.add(tr("room_pending").copy().withStyle(ChatFormatting.GRAY));
        else tip.add(tr("room_dispute").copy().withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    private static void sketch(GuiGraphics g, Item item, int x, int y, boolean struck) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.5f, 0.5f, 1f);
        g.renderItem(new ItemStack(item), 0, 0);
        g.pose().popPose();
        if (!struck) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // over the item
        for (int i = 0; i <= 7; i++) g.fill(x + i, y + 7 - i, x + i + 1, y + 8 - i, RED_INK);
        g.pose().popPose();
    }
}
