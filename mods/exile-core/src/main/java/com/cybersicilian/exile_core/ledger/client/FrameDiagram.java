package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The page and the world share a palette. Spaces are unconstrained, air is a real instruction. */
final class FrameDiagram {
    record Tile(Component label, ItemStack icon, List<Component> tip) {}
    final FrameGuide frame;
    final Map<Character, Tile> tiles = new HashMap<>();
    private final List<Map<Character, Integer>> counts = new ArrayList<>();

    FrameDiagram(FrameGuide frame) {
        this.frame = frame;
        Map<Character, Integer> total = new HashMap<>();
        for (var rows : frame.layers()) {
            Map<Character, Integer> layer = new LinkedHashMap<>();
            for (String row : rows) for (char key : row.toCharArray()) {
                if (key == ' ') continue;
                layer.merge(key, 1, Integer::sum);
                total.merge(key, 1, Integer::sum);
            }
            counts.add(layer);
        }
        frame.palette().forEach((key, material) -> {
            String choice = material.chosen();
            ResourceLocation id = choice.isEmpty() ? null : ResourceLocation.tryParse(choice);
            Block block = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
            ItemStack icon = block == Blocks.WATER ? new ItemStack(Items.WATER_BUCKET) : new ItemStack(block);
            Component name = choice.isEmpty() ? openName(material) : nameOf(choice);
            List<Component> tip = new ArrayList<>();
            tip.add(name);
            tip.add(tr("frames.total", total.getOrDefault(key, 0)));
            for (BlockMatcher option : material.options()) {
                if (option.kind() == BlockMatcher.Kind.EXACT && !option.value().equals(choice)) tip.add(nameOf(option.value()));
                if (option.kind() == BlockMatcher.Kind.TAG) tip.add(Component.literal("#" + option.value()));
                if (option.kind() == BlockMatcher.Kind.AIR && !choice.isEmpty()) tip.add(tr("frames.air"));
            }
            tiles.put(key, new Tile(name, icon, tip));
        });
    }

    private static Component nameOf(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? Component.literal(id) : BuiltInRegistries.BLOCK.getOptional(key)
                .<Component>map(Block::getName).orElse(Component.literal(id));
    }

    private static Component openName(FrameGuide.Material material) {
        for (var m : material.options()) {
            if (m.kind() == BlockMatcher.Kind.ANY) return tr("frames.free");
            if (m.kind() == BlockMatcher.Kind.AIR) return tr("frames.air");
        }
        return tr("frames.missing");
    }

    /** Draw the layer and a two-column key underneath it. Each cell or legend entry reveals all substitutions. */
    void draw(LedgerCtx c, int layer, int y, int bottom) {
        var rows = frame.layers().get(layer);
        var legend = counts.get(layer);
        int maxRows = Math.max(0, (bottom - y - 14 - frame.depth() * 6) / 13);
        int rowsShown = Math.min(maxRows, (legend.size() + 1) / 2);
        int keyTop = bottom - 13 * rowsShown;
        int cell = Math.min(29, Math.min(w() / frame.width(), (keyTop - y - 14) / frame.depth()));
        int x = c.rx() + (w() - cell * frame.width()) / 2;
        int top = y + (keyTop - y - 14 - cell * frame.depth()) / 2;
        for (int z = 0; z < rows.size(); z++) {
            for (int col = 0; col < frame.width(); col++) {
                char key = rows.get(z).charAt(col);
                int left = x + col * cell, at = top + z * cell;
                Tile tile = tiles.get(key);
                if (tile == null) {
                    LedgerInk.outline(c.g(), left, at, cell, cell, PAPER_SHADE);
                    continue;
                }
                c.g().fill(left, at, left + cell - 1, at + cell - 1, PAPER_EDGE);
                if (cell >= 16 && !tile.icon().isEmpty()) {
                    icon(c.g(), tile.icon(), left + 2, at + 2, cell - 5);
                } else {
                    float scale = Math.min(1f, (cell - 1) / 9f);
                    c.g().pose().pushPose();
                    c.g().pose().translate(left + (cell - 6 * scale) / 2, at + (cell - 8 * scale) / 2, 0);
                    c.g().pose().scale(scale, scale, 1);
                    c.text(Component.literal(String.valueOf(key)), 0, 0, INK);
                    c.g().pose().popPose();
                }
                c.hot().add(left, at, cell, cell, null, tile.tip());
            }
        }
        Component front = tr("frames.front");
        c.text(front, c.rx() + (w() - c.font().width(front)) / 2, top + rows.size() * cell + 2, FADED);
        int i = 0, colWidth = w() / 2;
        for (var entry : legend.entrySet()) {
            if (i >= 2 * rowsShown) break;
            int left = c.rx() + (i % 2) * colWidth, at = keyTop + 13 * (i / 2);
            i++;
            Tile tile = tiles.get(entry.getKey());
            if (tile == null) continue;
            c.text(Component.literal(entry.getKey().toString()), left, at, RED_INK);
            icon(c.g(), tile.icon(), left + 8, at - 2, 12);
            String line = entry.getValue() + "× " + tile.label().getString();
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(line, colWidth - 25), left + 22, at, INK, false);
            c.hot().add(left, at - 2, colWidth, 12, null, tile.tip());
        }
    }

    private static void icon(GuiGraphics g, ItemStack stack, int x, int y, int size) {
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16f, size / 16f, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
}
