package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.recipes.ItemThing;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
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
    private record Row(ItemStack stack, int required, int hand) {}
    private final Map<Item, Row> byItem = new LinkedHashMap<>();
    private List<Row> rows;
    private int handCells;
    final ListScroll scroll = new ListScroll();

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

    int add(BlockState state, ItemStack icon, int cells, boolean byHand, boolean exact) {
        if (cells == 0) return 0;
        boolean pair = state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE;
        byHand |= pair || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || state.hasProperty(BlockStateProperties.BED_PART) || icon.isEmpty() || !state.getFluidState().isEmpty();
        if (byHand) handCells += cells;
        int required = itemCount(state, cells, exact);
        if (!icon.isEmpty() && required > 0) {
            byItem.merge(icon.getItem(), new Row(icon, required, byHand ? required : 0),
                    (a, b) -> new Row(a.stack, a.required + b.required, a.hand + b.hand));
        }
        return required;
    }

    /** Fittings go on by hand after the structural course. Never include them in a drone order. */
    void fitting(ItemStack stack) {
        handCells++;
        byItem.merge(stack.getItem(),new Row(stack,1,1),
                (old, ignored) -> new Row(old.stack,old.required+1,old.hand+1));
        rows = null;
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
        var player = Minecraft.getInstance().player;
        for (int i = from; i < Math.min(rows.size(), from + fit); i++) {
            Row row = rows.get(i);
            int have = 0;
            if (player != null) for (var stack : player.getInventory().items)
                if (stack.is(row.stack.getItem())) have += stack.getCount();
            int y = top + 18 * (i - from);
            String amount = have + " / " + row.required;
            Component name = row.stack.getHoverName();
            c.g().renderItem(row.stack, x, y);
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(name.getString(), w() - 32 - c.font().width(amount)),
                    x + 20, y + 4, INK, false);
            if (row.hand > 0) c.text(Component.literal("*"), x + 15, y, RED_INK);
            c.right(amount, right, y + 4, have < row.required ? RED_INK : INK);
            var shortage = tr("frames.shortfall", Math.max(0, row.required - have), row.hand);
            c.hot().add(x, y, w(), 17, LedgerRecipes.making(row.stack), withSource(row.stack, List.of(name, shortage)));
        }
        scroll.arrows(c.g(), c.font(), x + 5, bottom - 10, fit, c.hot());
    }
}
