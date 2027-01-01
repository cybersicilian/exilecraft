package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerClient.blueprints;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;
import static com.cybersicilian.exile_core.ledger.client.MultiblocksPage.button;

import com.cybersicilian.exile_core.multiblock.BlueprintLabel;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Folders are derived from membership. Moving the last design out removes the empty folder. */
final class BlueprintFolders {
    final ListSearch<String> search = new ListSearch<>(tr("frames.folder_name"), s -> s, 1);
    private boolean open, starred;
    private String folder;
    private ResourceLocation editing;
    private List<Item> icons = List.of();
    private int iconPage;

    boolean open() { return open; }
    void close() { open = false; editing = null; icons = List.of(); }

    void showAll() {
        close();
        folder = null;
        starred = false;
    }

    void show(FrameGuide frame) {
        close();
        search.find("");
        search.scroll().home();
        open = true;
        if (frame == null) return;
        editing = frame.id();
        var choices = new LinkedHashSet<Item>();
        choices.add(BuiltInRegistries.ITEM.get(blueprints.label(editing).icon()));
        var player = Minecraft.getInstance().player;
        if (player != null) for (int i = 0; i < 9; i++) choices.add(player.getInventory().getItem(i).getItem());
        frame.palette().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            var state = blueprints.state(editing, e.getKey());
            if (state != null) choices.add(state.getBlock().asItem());
        });
        choices.addAll(List.of(Items.PAPER, Items.CHEST, Items.CRAFTING_TABLE, Items.OAK_DOOR, Items.MINECART,
                Items.REDSTONE, Items.IRON_PICKAXE, Items.WHEAT, Items.LANTERN, Items.BOOK, Items.COMPASS, Items.BRICKS));
        choices.remove(Items.AIR);
        icons = List.copyOf(choices);
        iconPage = 0;
    }

    private Component name(String value) {
        if (value == null) return tr("frames.all");
        return value.isEmpty() ? tr("frames.unfiled") : Component.literal(value);
    }

    boolean includes(FrameGuide frame) {
        if (folder == null && !starred) return true;
        if (!blueprints.personal(frame.id())) return false;
        var label = blueprints.label(frame.id());
        return (!starred || label.starred()) && (folder == null || folder.equals(label.folder()));
    }

    void filters(LedgerCtx c, int x, int y, int width, Runnable reset) {
        String title = c.font().plainSubstrByWidth(name(folder).getString(), width - 36);
        button(c, x, y, width - 24, Component.literal(title + " ▼"), "folders_tip", () -> show(null));
        button(c, x + width - 22, y, 20, Component.literal(starred ? "★" : "☆"), "stars_tip", () -> {
            starred = !starred;
            reset.run();
        });
    }

    private void pick(String value, Runnable reset) {
        if (editing != null) {
            blueprints.file(editing, blueprints.label(editing).in(value));
            if (folder != null) folder = value;
        } else folder = value;
        reset.run();
        close();
    }

    void draw(LedgerCtx c, List<FrameGuide> designs, Runnable reset) {
        int x = c.lx(), y = c.top() + 20;
        button(c, x, y, 52, tr("frames.back"), "back_tip", this::close);
        c.text(tr(editing == null ? "frames.folders" : "frames.organize"), x + 59, y + 3, INK);
        y += 19;
        if (editing != null) {
            y = drawIcons(c, x, y);
            c.text(tr("frames.move"), x, y, BRASS_DARK);
            y += 13;
        }
        Map<String, Integer> counts = new TreeMap<>();
        for (var f : designs) counts.merge(blueprints.label(f.id()).folder(), 1, Integer::sum);
        int half = w() / 2;
        if (editing == null) button(c, x, y, half - 2, name(null), "all_tip", () -> pick(null, reset));
        button(c, editing == null ? x + half : x, y, editing == null ? half : w(), name(""),
                "unfiled_tip", () -> pick("", reset));
        y += 18;
        counts.remove("");
        int start = search.draw(c.g(), c.font(), x, y, w(), List.copyOf(counts.keySet()), List.of(), c.hot());
        String typed = search.typed().strip();
        String clean = BlueprintLabel.DEFAULT.in(typed).folder();
        if (editing != null && !typed.isEmpty() && !counts.containsKey(typed)) {
            boolean valid = !clean.isEmpty() && clean.equals(typed);
            button(c, x, start, w(), valid ? tr("frames.create", c.font().plainSubstrByWidth(clean, w() - 20)) : tr("frames.long_name"),
                    "create_tip", valid ? () -> pick(clean, reset) : null);
            start += 17;
        }
        var rows = search.kept();
        int fit = Math.max(1, (c.bottom() - start - 13) / 15);
        int from = search.scroll().from(rows.size(), fit, x, start, w(), c.bottom() - start);
        String current = editing == null ? folder : blueprints.label(editing).folder();
        for (int i = from; i < Math.min(rows.size(), from + fit); i++, start += 15) {
            String row = rows.get(i);
            boolean on = row.equals(current);
            if (on) c.g().fill(x, start - 2, x + w(), start + 11, PAPER_SHADE);
            c.text(Component.literal((on ? "▶ " : "· ") + c.font().plainSubstrByWidth(row, w() - 52)),
                    x + 2, start, on ? RED_INK : INK);
            c.right(Integer.toString(counts.get(row)), x + w() - 3, start, FADED);
            c.hot().add(x, start - 2, w(), 14, () -> pick(row, reset), List.of(name(row)));
        }
        if (rows.isEmpty() && typed.isEmpty() && editing == null) c.wrap(tr("frames.empty_folders"), x, start, FADED);
        search.scroll().arrows(c.g(), c.font(), x + 5, c.bottom() - 10, fit, c.hot());
    }

    private int drawIcons(LedgerCtx c, int x, int y) {
        var label = blueprints.label(editing);
        c.text(tr("frames.icon"), x, y, BRASS_DARK);
        int columns = w() / 20, perPage = columns * 2;
        if (icons.size() > perPage) {
            button(c, x + w() - 42, y - 3, 19, Component.literal("◀"), "previous", iconPage > 0 ? () -> iconPage-- : null);
            button(c, x + w() - 20, y - 3, 19, Component.literal("▶"), "next",
                    (iconPage + 1) * perPage < icons.size() ? () -> iconPage++ : null);
        }
        for (int i = 0; i < perPage && i + iconPage * perPage < icons.size(); i++) {
            Item item = icons.get(i + iconPage * perPage);
            var id = BuiltInRegistries.ITEM.getKey(item);
            int left = x + i % columns * 20, top = y + 13 + i / columns * 20;
            if (id.equals(label.icon())) LedgerInk.outline(c.g(), left, top, 19, 19, RED_INK);
            c.g().renderItem(new ItemStack(item), left + 1, top + 1);
            c.hot().add(left, top, 19, 19, () -> blueprints.file(editing, blueprints.label(editing).withIcon(id)),
                    List.of(item.getDescription(), tr("frames.icon_tip")));
        }
        return y + 58;
    }

    static void row(LedgerCtx c, ResourceLocation id, int x, int y, Runnable organize) {
        var label = blueprints.label(id);
        var icon = new ItemStack(BuiltInRegistries.ITEM.get(label.icon()));
        c.g().pose().pushPose();
        c.g().pose().translate(x + 11, y - 2, 0);
        c.g().pose().scale(.75f, .75f, 1);
        c.g().renderItem(icon, 0, 0);
        c.g().pose().popPose();
        c.hot().add(x + 10, y - 2, 14, 13, organize, List.of(tr("frames.organize_tip")));
        if (!label.folder().isEmpty())
            c.right(c.font().plainSubstrByWidth(label.folder(), 68), x + w() - 18, y, BRASS_DARK);
        c.right(label.starred() ? "★" : "☆", x + w() - 3, y, label.starred() ? GOLD : FADED);
        c.hot().add(x + w() - 15, y - 2, 15, 13, () -> blueprints.file(id, label.toggleStar()),
                List.of(tr(label.starred() ? "frames.unstar" : "frames.star")));
    }
}
