package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.recipes.ItemThing;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Count a complete design once. Facing variants share stock. Carried amounts stay live. */
final class FrameMaterials {
    private record Row(List<ItemStack> choices, int required, int hand) {}

    private static Set<Item> choices(ItemStack icon, List<BlockMatcher> options) {
        Set<Item> items = new LinkedHashSet<>();
        items.add(icon.getItem());
        for (var option : options) {
            var id = ResourceLocation.tryParse(option.value());
            if (id == null) continue;
            if (option.kind() == BlockMatcher.Kind.EXACT)
                BuiltInRegistries.BLOCK.getOptional(id).ifPresent(block -> items.add(block.asItem()));
            if (option.kind() == BlockMatcher.Kind.TAG)
                BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, id))
                        .forEach(block -> items.add(block.value().asItem()));
        }
        items.remove(Items.AIR);
        return items;
    }

    private static long count(Map<String, Long> stock, ItemStack stack) {
        return stock.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 0L);
    }
    private final Map<Set<Item>, Row> byItem = new LinkedHashMap<>();
    private List<Row> rows;
    private int handCells;
    private final Map<Row, Integer> selected = new java.util.HashMap<>();
    private int left, firstY, firstRow, endRow;

    boolean scroll(double x, double y, double delta, boolean shift) {
        int index = firstRow + (int) ((y - firstY) / 18);
        if (shift && x >= left && x < left + w() && y >= firstY && index < endRow) {
            var row = rows.get(index);
            if (row.choices.size() > 1) {
                int current = selected.getOrDefault(row, 0);
                selected.put(row, Math.floorMod(current + (delta < 0 ? 1 : -1), row.choices.size()));
                return true;
            }
        }
        return scroll.scrolled(x, y, delta);
    }

    private final ListScroll scroll = new ListScroll();

    // A plan counts spaces. A shopping list counts items. Authored frames use one key
    // for both halves of each door. Personal blueprints supply exact states per key.
    static int itemCount(BlockState state, int cells, boolean exact) {
        // An authored river is a site requirement. Keep source buckets for personal schematics.
        if (!exact && state.is(Blocks.WATER)) return 0;
        if (state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE) return 2 * cells;
        if (state.getBlock() instanceof DoorBlock) {
            if (!exact) return (cells + 1) / 2;
            if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) return 0;
        }
        return cells;
    }

    /** The same source and recipe action are available from the shopping list, key and diagram. */
    static List<Component> withSource(ItemStack stack, List<Component> facts) {
        if (stack.isEmpty()) return facts;
        var tip = new ArrayList<>(facts);
        var source = ItemThing.source(stack);
        if (source != null) tip.add(source);
        tip.add(LedgerRecipes.makingTip());
        return tip;
    }

    int add(BlockState state, ItemStack icon, int cells, boolean byHand, boolean exact, List<BlockMatcher> options) {
        if (cells == 0) return 0;
        boolean pair = state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
        byHand |= pair || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || state.hasProperty(BlockStateProperties.BED_PART) || icon.isEmpty() || !state.getFluidState().isEmpty();
        if (byHand) handCells += cells;
        int required = itemCount(state, cells, exact);
        if (!icon.isEmpty() && required > 0) {
            var items = choices(icon, exact ? List.of() : options);
            byItem.merge(items, new Row(items.stream().map(ItemStack::new).toList(), required, byHand ? required : 0),
                    (a, b) -> new Row(a.choices, a.required + b.required, a.hand + b.hand));
        }
        return required;
    }

    private static int firstAvailable(Row row, Map<String, Long> stock) {
        for (int i = 0; i < row.choices.size(); i++)
            if (count(stock, row.choices.get(i)) > 0) return i;
        return 0;
    }

    void draw(LedgerCtx c, int top, int bottom) {
        if (rows == null) rows = List.copyOf(byItem.values());
        int x = c.rx(), right = x + w();
        c.text(tr("frames.hand_cells", handCells), x, top, handCells > 0 ? RED_INK : FADED);
        c.right(tr("frames.carried").getString(), right, top, INK);
        c.hot().add(x, top, w(), 11, null, List.of(tr("frames.stock_tip"), tr("frames.hand_tip")));
        top += 13;
        int fit = Math.max(1, (bottom - top - 11) / 18);
        int from = scroll.from(rows.size(), fit, x, top, w(), bottom - top);
        left = x;
        firstY = top;
        firstRow = from;
        endRow = Math.min(rows.size(), from + fit);
        var stock = ThingPage.store();
        for (int i = from; i < Math.min(rows.size(), from + fit); i++) {
            Row row = rows.get(i);
            long have = 0;
            for (var choice : row.choices) have += count(stock, choice);
            int active = selected.computeIfAbsent(row, ignored -> firstAvailable(row, stock));
            ItemStack shown = row.choices.get(active);
            int y = top + 18 * (i - from);
            String amount = have + " / " + row.required;
            Component name = shown.getHoverName();
            String more = row.choices.size() > 1 ? " +" + (row.choices.size() - 1) : "";
            c.g().renderItem(shown, x, y);
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(name.getString(), w() - 32 - c.font().width(amount + more)) + more,
                    x + 20, y + 4, INK, false);
            if (row.hand > 0) c.text(Component.literal("*"), x + 15, y, RED_INK);
            c.right(amount, right, y + 4, have < row.required ? RED_INK : INK);
            var shortage = tr("frames.shortfall", Math.max(0, row.required - have), row.hand);
            var facts = new ArrayList<>(List.of(name, shortage));
            if (row.choices.size() > 1) {
                facts.add(tr("frames.variants"));
                int start = active / 6 * 6;
                for (int j = start; j < Math.min(start + 6, row.choices.size()); j++) {
                    var choice = row.choices.get(j);
                    facts.add(Component.literal((j == active ? "› " : "") + count(stock, choice) + " × ")
                            .append(choice.getHoverName()));
                }
            }
            c.hot().add(x, y, w(), 17, LedgerRecipes.making(shown), withSource(shown, facts));
        }
        scroll.arrows(c.g(), c.font(), x + 5, bottom - 10, fit, c.hot());
    }
}
