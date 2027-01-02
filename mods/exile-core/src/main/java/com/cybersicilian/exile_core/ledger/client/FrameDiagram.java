package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.form.RetrofitPlans;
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
    private static final int WINDOW = 16;
    private int colStart, rowStart;
    final FrameGuide frame;
    final FrameMaterials materials = new FrameMaterials();
    final int layout;
    final Map<Character, Tile> tiles = new HashMap<>();
    private final List<Map<Character, Integer>> counts = new ArrayList<>();

    interface Inlay {
        Component edge();
        void mark(LedgerCtx c, int x, int y, int cell, int row, char key);
    }

    private final Inlay inlay;
    final FittingRoute fittings;
    FrameDiagram(FrameGuide frame) { this(frame,null,null); }
    FrameDiagram(FrameGuide frame, Inlay inlay) { this(frame,inlay,null); }

    FrameDiagram(FrameGuide frame, Inlay inlay, FittingRoute fittings) {
        this.inlay = inlay;
        this.fittings = fittings;
        if (fittings != null) for (var mark : fittings.marks()) materials.fitting(mark.stack());
        this.frame = frame;
        layout = com.cybersicilian.exile_core.multiblock.ConstructionOrders.layout(frame);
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
            int cells = total.getOrDefault(key, 0);
            tip.add(tr("frames.total", cells));
            if (frame.family().equals("millstone_basin")) {
                String note=switch (key) {
                    case 'R' -> "runner";
                    case 'O' -> "out";
                    case 'I' -> "input";
                    case 'X' -> "clear";
                    case 'H' -> "drive";
                    default -> "";
                };
                if (!note.isEmpty()) tip.add(Component.translatable("exile_core.millstone_basin."+note+"_hint"));
            }
            var provider = inlay == null ? LedgerClient.blueprints : null;
            var exact = provider == null ? null : provider.state(frame.id(), key);
            var state = exact == null ? block.defaultBlockState() : exact;
            if (RetrofitPlans.is(frame.id()) && key == RetrofitPlans.ANCHOR) {
                tip.add(RetrofitPlans.post(frame.id()) ?
                        Component.translatableWithFallback("exile_core.ledger.frames.post", "Aim at the side to watch") :
                        Component.translatableWithFallback("exile_core.ledger.frames.anchor","Existing controller • aim here"));
                if (RetrofitPlans.post(frame.id())) {
                    tip.add(ServicePostNotes.hint(frame.family()));
                    tip.add(Component.translatableWithFallback("exile_core.ledger.frames.service_feed",
                            "Supply the station separately. Keep its approach clear."));
                    tip.add(Component.translatableWithFallback("exile_core.ledger.frames.post_wire",
                            "Signal Wire reports readings only."));
                }
            } else if (block != Blocks.AIR || !choice.isEmpty() && !"minecraft:air".equals(choice)
                    || choice.isEmpty() && material.options().stream()
                    .noneMatch(m -> m.kind() == BlockMatcher.Kind.ANY || m.kind() == BlockMatcher.Kind.AIR)) {
                if (block instanceof com.cybersicilian.exile_core.multiblock.form.MachineFrame) {
                    tip.add(tr("frames.direct"));
                    tip.add(tr("frames.branch"));
                }
                int units = materials.add(state, icon, cells, provider != null && !provider.automatic(state), exact != null);
                if (block == Blocks.WATER && exact == null) tip.add(tr("frames.current"));
                else if (units != cells) tip.add(tr("frames.units", units));
            }
            for (BlockMatcher option : material.options()) {
                if (option.kind() == BlockMatcher.Kind.EXACT && !option.value().equals(choice)) tip.add(nameOf(option.value()));
                if (option.kind() == BlockMatcher.Kind.TAG) tip.add(Component.literal("#" + option.value()));
                if (option.kind() == BlockMatcher.Kind.AIR && !choice.isEmpty()) tip.add(tr("frames.air"));
            }
            tiles.put(key, new Tile(name, icon, FrameMaterials.withSource(icon, tip)));
        });
    }

    FrameDiagram refit(FittingRoute route) {
        var changed = new FrameDiagram(frame,inlay,route);
        changed.colStart = colStart;
        changed.rowStart = rowStart;
        return changed;
    }

    static Component nameOf(String id) {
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
        int width = Math.min(frame.width() - colStart, WINDOW);
        int depth = Math.min(frame.depth() - rowStart, WINDOW);
        if (frame.width() > WINDOW || frame.depth() > WINDOW) {
            int x = c.rx();
            nav(c, x, y, "◀", colStart > 0 ? () -> colStart -= WINDOW : null);
            nav(c, x + 19, y, "▶", colStart + WINDOW < frame.width() ? () -> colStart += WINDOW : null);
            nav(c, x + w() - 38, y, "▲", rowStart > 0 ? () -> rowStart -= WINDOW : null);
            nav(c, x + w() - 19, y, "▼", rowStart + WINDOW < frame.depth() ? () -> rowStart += WINDOW : null);
            String region = (colStart + 1) + "–" + (colStart + width) + " × " + (rowStart + 1) + "–" + (rowStart + depth);
            c.text(Component.literal(region), x + (w() - c.font().width(region)) / 2, y + 2, INK);
            y += 14;
        }
        int maxRows = Math.max(0, (bottom - y - 14 - depth * 6) / 13);
        int rowsShown = Math.min(maxRows, (legend.size() + 1) / 2);
        int keyTop = bottom - 13 * rowsShown;
        int cell = Math.min(29, Math.max(1, Math.min(w() / width, (keyTop - y - 14) / depth)));
        int x = c.rx() + (w() - cell * width) / 2;
        int top = y + (keyTop - y - 14 - cell * depth) / 2;
        for (int z = 0; z < depth; z++) {
            for (int col = 0; col < width; col++) {
                char key = rows.get(rowStart + z).charAt(colStart + col);
                int left = x + col * cell, at = top + z * cell;
                Tile tile = tiles.get(key);
                if (tile == null) {
                    LedgerInk.outline(c.g(), left, at, cell, cell, PAPER_SHADE);
                    continue;
                }
                c.g().fill(left, at, left + cell - 1, at + cell - 1, PAPER_EDGE);
                if ((cell >= 16 || key > 127) && !tile.icon().isEmpty()) {
                    icon(c.g(), tile.icon(), left + 1, at + 1, Math.max(1, cell - 3));
                } else {
                    float scale = Math.min(1f, (cell - 1) / 9f);
                    c.g().pose().pushPose();
                    c.g().pose().translate(left + (cell - 6 * scale) / 2, at + (cell - 8 * scale) / 2, 0);
                    c.g().pose().scale(scale, scale, 1);
                    c.text(Component.literal(String.valueOf(key)), 0, 0, INK);
                    c.g().pose().popPose();
                }
                if (inlay != null) inlay.mark(c,left,at,cell,rowStart + z,key);
                var tip = fittings == null ? tile.tip() : fittings.mark(c,left,at,cell,colStart+col,layer,rowStart+z,tile.tip());
                c.hot().add(left, at, cell, cell, LedgerRecipes.making(tile.icon()), tip);
            }
        }
        Component front = inlay == null ? tr("frames.front") : inlay.edge();
        c.text(front, c.rx() + (w() - c.font().width(front)) / 2, top + depth * cell + 2, FADED);
        int i = 0, colWidth = w() / 2;
        for (var entry : legend.entrySet()) {
            if (i >= 2 * rowsShown) break;
            int left = c.rx() + (i % 2) * colWidth, at = keyTop + 13 * (i / 2);
            i++;
            Tile tile = tiles.get(entry.getKey());
            if (tile == null) continue;
            if (entry.getKey() < 128) c.text(Component.literal(entry.getKey().toString()), left, at, RED_INK);
            icon(c.g(), tile.icon(), left + 8, at - 2, 12);
            String line = entry.getValue() + "× " + tile.label().getString();
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(line, colWidth - 25), left + 22, at, INK, false);
            c.hot().add(left, at - 2, colWidth, 12, LedgerRecipes.making(tile.icon()), tile.tip());
        }
    }

    private static void nav(LedgerCtx c, int x, int y, String arrow, Runnable go) {
        c.g().fill(x, y, x + 17, y + 12, PAPER_SHADE);
        c.text(Component.literal(arrow), x + 5, y + 2, go == null ? FADED : INK);
        c.hot().add(x, y, 17, 12, go, List.of(tr("frames.pan")));
    }

    static void icon(GuiGraphics g, ItemStack stack, int x, int y, int size) {
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16f, size / 16f, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
}
