package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.Aesthetics;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.RoomReading;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * One room on the Home page's right: its kind and hearth marks, what it lacks, a cutaway sketch of it
 * ({@link RoomSketch}), then its quality and its aesthetics. Quality has every kind of furnishing as an item, its count, what it adds and in gold
 * what one more would. Aesthetics has the Realtor's grade with what they praised and, struck through, what they
 * faulted, then the decoration they saw. A kind any room has use for and this one is without is an empty place. At the
 * foot, the room's size, light, worked walls and litter.
 */
final class HomeRoomPage {
    /** The kinds of furnishing any room has use for, with an item to stand for each where the room has none. */
    private static final Map<String, Item> USES = new LinkedHashMap<>(), LOOKS = new LinkedHashMap<>();

    static {
        USES.put("seat", Items.OAK_STAIRS);
        USES.put("table", BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("handcrafted:oak_table")).orElse(Items.OAK_SLAB));
        USES.put("storage", Items.CHEST);
        USES.put("shelf", Items.BOOKSHELF);
        USES.put("lamp", Items.LANTERN);
        LOOKS.put("picture", Items.PAINTING);
        LOOKS.put("plant", Items.FLOWER_POT);
        LOOKS.put("rug", Items.RED_CARPET);
        LOOKS.put("banner", Items.WHITE_BANNER);
        LOOKS.put("trophy", Items.SKELETON_SKULL);
        LOOKS.put("decor", Items.DECORATED_POT);
        LOOKS.put(HomeScore.WINDOW, Items.GLASS_PANE);
        LOOKS.put(HomeScore.DECORATION, Items.CHISELED_STONE_BRICKS);
    }

    private static final int CELL = 33, CELL_H = 40, SLOT = 18, HEARTH = 8;
    /** What a full bar stands for: the fifth hearth mark's score, and the best grade's. */
    private static final double FULL_QUALITY = 48, FULL_LOOKS = Aesthetics.Grade.SPLENDID.points();
    private static final int LOOKS_INK = 0xFF5C88B8, QUALITY_INK = 0xFFB8782E;

    private HomeRoomPage() {}

    static void draw(LedgerCtx c, int index, LedgerView.HomeRoom hr) {
        HouseData.Room r = hr.room();
        RoomReading read = r.reading();
        int x = c.rx(), y = c.top();
        c.header(title(r), x);
        int named = Math.round(c.font().width(title(r)) * 1.25f) + 6;   // headers are drawn at 1.25 (LedgerInk.header)
        c.hot().add(x, y, Math.min(named - 4, w() - 5 * (HEARTH + 1) - 16), 13, null, about(hr));
        WatchMark.mark(c, "room_" + r.type().toLowerCase(java.util.Locale.ROOT), x + named, y + 2);   // how such a room is made
        HomePage.hearths(c.g(), hr.tier(), x + w() - 5 * (HEARTH + 1), y + 2, HEARTH);
        dispute(c, index, r, x + w() - 5 * (HEARTH + 1) - 12, y + 2);
        y += 19;
        for (String p : r.problems()) {
            HomePage.lack(c.g(), p, x, y, 8);
            c.text(tr("lack." + p), x + 12, y, RED_INK);
            y += 11;
        }
        int foot = c.bottom() - 18, sketch = foot - 10 - y - 23 - rows(parts(read, false), USES) * CELL_H - 41 - rows(parts(read, true), LOOKS) * (SLOT + 4);
        boolean sketched = RoomSketch.draw(c, c.view().home(), index, x, y, w(), sketch);
        if (sketched) y += sketch;
        y = section(c, "quality", HomePage.figure(read.quality()), read.quality() / FULL_QUALITY, QUALITY_INK, x, y + 3);
        y = pieces(c, parts(read, false), USES, CELL_H, x, y);
        y = sketched ? y + 4 : Math.max(y + 7, (c.top() + c.bottom()) / 2 + 4);
        y = section(c, "aesthetics", read.assessed() ? HomePage.figure(read.aesthetics()) : "–", read.aesthetics() / FULL_LOOKS, LOOKS_INK, x, y);
        verdict(c, read, x + 20, y - 2);
        y = pieces(c, parts(read, true), LOOKS, SLOT + 4, x, y + 17);
        factors(c, read, x, Math.max(y + 4, foot));
    }

    private static MutableComponent title(HouseData.Room r) {
        MutableComponent name = HomePage.roomName(r.type()).copy();
        return r.source().equals("pending") ? name.append("…").withStyle(ChatFormatting.ITALIC) : name;
    }

    /** The header's hover: how the room keeps, how much of it counts, and how its kind was settled. */
    private static List<Component> about(LedgerView.HomeRoom hr) {
        List<Component> tip = new ArrayList<>();
        tip.add(HomePage.roomName(hr.room().type()).copy().withStyle(ChatFormatting.GOLD));
        if (hr.room().problems().isEmpty()) HomePage.share(hr.share(), tip);
        String[] b = hr.bands();
        if (b.length == 3) tip.add(tr("room_climate", tr("warmth." + b[0]), tr("wetness." + b[1]), tr("keeps." + b[2]))
                .copy().withStyle(ChatFormatting.DARK_AQUA));
        if (hr.room().source().equals("judge")) tip.add(tr("room_judged").copy().withStyle(ChatFormatting.BLUE));
        if (hr.room().source().equals("pending")) tip.add(tr("room_pending").copy().withStyle(ChatFormatting.GRAY));
        return tip;
    }

    /** A wax seal by the name, blue when the judge named the room: click it when that isn't what the room is. */
    private static void dispute(LedgerCtx c, int index, HouseData.Room r, int x, int y) {
        boolean pending = r.source().equals("pending");
        int wax = pending ? FADED : r.source().equals("judge") ? RESONANT : RED_INK;
        c.g().fill(x + 1, y, x + 7, y + 8, wax);
        c.g().fill(x, y + 1, x + 8, y + 7, wax);
        c.g().fill(x + 2, y + 2, x + 4, y + 3, 0x55FFFFFF);
        c.hot().add(x - 1, y - 1, 10, 10, pending ? null : () -> {
            c.send().accept(Ledger.Action.CONTEST_ROOM, Integer.toString(index));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 1f));
        }, List.of(tr(pending ? "room_pending" : "room_dispute")));
    }

    private static List<RoomReading.Part> parts(RoomReading read, boolean aesthetic) {
        return read.parts().stream().filter(p -> p.aesthetic() == aesthetic).toList();
    }

    /** One of the two readings: its icon, figure and bar. */
    private static int section(LedgerCtx c, String stat, String value, double share, int ink, int x, int y) {
        GuiGraphics g = c.g();
        g.blitSprite(sprite("stat/" + stat), x, y, 16, 16);
        c.text(tr(stat), x + 20, y, INK);
        c.right(value, x + w(), y, INK);
        LedgerInk.bar(g, x + 20, y + 10, w() - 20, 5, (float) share, ink);
        c.hot().add(x, y, w(), 16, null, List.of(tr(stat).copy().withStyle(ChatFormatting.GOLD), tr(stat + "_tip")));
        return y + 20;
    }

    /** The Realtor's grade, then what they praised and, struck through, what they faulted. */
    private static void verdict(LedgerCtx c, RoomReading r, int x, int y) {
        Component grade = tr(r.assessed() ? "grade." + r.grade() : "unassessed");
        c.text(grade, x, y + 4, r.assessed() ? INK : FADED);
        int end = x + c.font().width(grade);
        if (r.changed()) {
            Component changed = tr("assessed_changed");
            c.text(changed, end + 8, y + 4, RED_INK);
            end += 8 + c.font().width(changed);
        }
        c.hot().add(x, y, end - x, 16, null, List.of(tr(r.assessed() && !r.changed() ? "assessed_tip" : "unassessed_tip")));
        int right = x + w() - 20;
        if (aspect(c, r.fault(), true, right - 16, y)) right -= 22;
        aspect(c, r.praise(), false, right - 16, y);
    }

    private static boolean aspect(LedgerCtx c, String id, boolean fault, int x, int y) {
        if (id.isEmpty() || id.equals(Aesthetics.Aspect.NONE.id())) return false;
        switch (id) {
            case "walls" -> icon(c, "stat/room_walls", x, y);
            case "space" -> icon(c, "stat/room_size", x, y);
            case "furniture" -> icon(c, "stat/quality", x, y);
            case "light" -> c.g().renderItem(new ItemStack(Items.LANTERN), x, y);
            case "colour" -> c.g().renderItem(new ItemStack(Items.MAGENTA_DYE), x, y);
            case "tidiness" -> c.g().renderItem(new ItemStack(Items.BRUSH), x, y);
            default -> c.g().renderItem(new ItemStack(Items.PAINTING), x, y);
        }
        if (fault) HomePage.strike(c.g(), x, y, 16);
        else HomePage.tick(c.g(), x + 10, y + 10);
        c.hot().add(x, y, 16, 16, null, List.of(tr((fault ? "fault." : "praise.") + id)));
        return true;
    }

    /** How many rows {@link #pieces} takes. */
    private static int rows(List<RoomReading.Part> parts, Map<String, Item> kinds) {
        int n = parts.size(), columns = Math.max(1, w() / CELL);
        for (String kind : kinds.keySet()) if (parts.stream().noneMatch(p -> p.category().equals(kind))) n++;
        return Math.max(1, (n + columns - 1) / columns);
    }

    /** The pieces that make a reading up, and an empty place for each kind wanting. */
    private static int pieces(LedgerCtx c, List<RoomReading.Part> parts, Map<String, Item> kinds, int cellH, int x, int y) {
        int col = 0, columns = Math.max(1, w() / CELL);
        for (RoomReading.Part p : parts) {
            if (col == columns) { col = 0; y += cellH; }
            piece(c, p, x + col++ * CELL, y);
        }
        for (Map.Entry<String, Item> e : kinds.entrySet()) {
            if (parts.stream().anyMatch(p -> p.category().equals(e.getKey()))) continue;
            if (col == columns) { col = 0; y += cellH; }
            wanting(c, e.getKey(), e.getValue(), x + col++ * CELL, y);
        }
        return y + cellH;
    }

    /** One kind of piece in its place; a furnishing with what it adds, decoration only to be seen. */
    private static void piece(LedgerCtx c, RoomReading.Part p, int x, int y) {
        GuiGraphics g = c.g();
        g.fill(x, y, x + SLOT, y + SLOT, PAPER_EDGE);
        g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, PAPER_SHADE);
        ItemStack stack = stack(p);
        g.renderItem(stack, x + 1, y + 1);
        if (p.count() > 1) g.renderItemDecorations(c.font(), stack, x + 1, y + 1, Integer.toString(p.count()));
        Component kind = tr("piece", kind(p.category()), p.count()).copy().withStyle(ChatFormatting.GOLD);
        if (p.aesthetic()) {
            c.hot().add(x, y, SLOT, SLOT, LedgerRecipes.making(stack), List.of(kind, LedgerRecipes.makingTip()));
            return;
        }
        String adds = HomePage.figure(p.adds());
        g.drawString(c.font(), adds, x + (SLOT - c.font().width(adds)) / 2 + 1, y + SLOT + 2, INK, false);
        if (p.next() >= 0.05) {
            String next = "+" + HomePage.figure(p.next());
            g.drawString(c.font(), next, x + (SLOT - c.font().width(next)) / 2 + 1, y + SLOT + 11, GOLD, false);
        }
        c.hot().add(x, y, SLOT, CELL_H - 2, LedgerRecipes.making(stack), List.of(kind, tr("piece_adds", figure(p.adds())),
                tr(p.next() < 0.05 ? "piece_full" : "piece_next", figure(p.next())).copy().withStyle(ChatFormatting.GRAY), LedgerRecipes.makingTip()));
    }

    /** A kind the room is without: its place dashed, the thing faint in it. */
    private static void wanting(LedgerCtx c, String category, Item item, int x, int y) {
        GuiGraphics g = c.g();
        g.renderItem(new ItemStack(item), x + 1, y + 1);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // paper over the item, so it shows as a faint sketch
        g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xC0000000 | PAPER & 0xFFFFFF);
        HomePage.dashed(g, x, y, SLOT, SLOT);
        g.pose().popPose();
        Component none = tr("piece_none", kind(category)).copy().withStyle(ChatFormatting.GOLD);
        ItemStack want = new ItemStack(item);   // the missing piece is one click from what makes it (#2554)
        c.hot().add(x, y, SLOT, SLOT, LedgerRecipes.making(want), RoomScore.AESTHETIC.contains(category) ? List.of(none, LedgerRecipes.makingTip())
                : List.of(none, tr("piece_first").copy().withStyle(ChatFormatting.GRAY), LedgerRecipes.makingTip()));
    }

    /** What the furnishings are multiplied by (the room's size and light), how much of its walls is worked, and what litter takes off. */
    private static void factors(LedgerCtx c, RoomReading r, int x, int y) {
        c.g().fill(x, y - 4, x + w(), y - 3, PAPER_EDGE);
        int step = w() / 4;
        icon(c, "stat/room_size", x, y);
        factor(c, "×" + figure(r.size()), r.size() < 1, x, y, step, tr("factor.size", figure(r.size())),
                r.size() < 1.25 ? tr("factor.size_at", r.floor(), 36) : tr("factor.size_full"));
        c.g().renderItem(new ItemStack(Items.LANTERN), x + step, y);
        factor(c, "×" + figure(r.light()), r.light() < 1, x + step, y, step, tr("factor.light", figure(r.light())),
                r.light() < 1 ? tr("factor.light_at", r.lamps(), 4) : tr("factor.light_full"));
        icon(c, "stat/room_walls", x + 2 * step, y);
        long bare = Math.round((1 - r.finish()) / (1 - RoomScore.BARE_FINISH) * 100);
        factor(c, 100 - bare + "%", bare > 0, x + 2 * step, y, step, tr("factor.walls", 100 - bare), tr(bare > 0 ? "factor.walls_at" : "factor.walls_full"));
        if (r.litter() <= 0) return;
        c.g().renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("exile_core", "garbage"))), x + 3 * step, y);
        factor(c, "−" + figure(r.litter() * HomeScore.GARBAGE_PENALTY), true, x + 3 * step, y, step, tr("factor.litter", figure(r.litter() * HomeScore.GARBAGE_PENALTY)),
                tr("factor.litter_at"));
    }

    private static void icon(LedgerCtx c, String name, int x, int y) { c.g().blitSprite(sprite(name), x, y, 16, 16); }

    private static void factor(LedgerCtx c, String value, boolean short_, int x, int y, int width, Component name, Component why) {
        c.text(Component.literal(value), x + 19, y + 4, short_ ? RED_INK : INK);
        c.hot().add(x, y, width - 2, 16, null, List.of(name.copy().withStyle(ChatFormatting.GOLD), why));
    }

    /** Two decimals, trailing zeros off, at your Precision (#2142): exact from Dead On, "ish" below. */
    static String figure(double v) {
        return Figures.read(v, 2, false, com.cybersicilian.exile_core.skills.Senses.precision());
    }

    static Component kind(String category) {
        return Component.translatableWithFallback("exile_core.furnishing." + category,
                category.isEmpty() ? "?" : Character.toUpperCase(category.charAt(0)) + category.substring(1).replace('_', ' '));
    }

    private static ItemStack stack(RoomReading.Part p) {
        ResourceLocation id = ResourceLocation.tryParse(p.item());
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) item = USES.getOrDefault(p.category(), LOOKS.getOrDefault(p.category(), Items.ITEM_FRAME));
        return new ItemStack(item);
    }
}
