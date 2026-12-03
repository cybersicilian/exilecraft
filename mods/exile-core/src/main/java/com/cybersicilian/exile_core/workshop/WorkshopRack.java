package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.ui.board.BoardSide;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The recipe-card rack on a workshop's table (docs/workshops-in-the-world.md, #1157): the stump's card rack and
 * messages ({@code crafting/RackPayloads}), with a workshop's recipes as its cards. Lit cards can be made in this room
 * now from the worker's inventory, the <i>in</i> crates and the room's storage; dimmed ones are one ingredient short.
 * Each card's slip lists what goes in, with what is short in shade, and what comes out, byproducts too.
 * A pick comes back to the table as a {@link com.cybersicilian.exile_core.crafting.RackHost} and starts the batch.
 * It replaces stepping through ghosts one right-click at a time.
 */
public final class WorkshopRack {
    private WorkshopRack() {}

    /** The cards for these recipes: ready ones first, then those one ingredient short. */
    public static List<RackPayloads.Card> cards(List<WorkshopRecipes.Recipe> options, List<IItemHandler> sources) {
        List<RackPayloads.Card> ready = new ArrayList<>(), shortOne = new ArrayList<>();
        Set<Item> present = present(sources);
        for (WorkshopRecipes.Recipe r : options) {
            boolean[] short_ = WorkshopCraft.shortOnes(r, sources);
            int missing = 0;
            for (boolean s : short_) if (s) missing++;
            if (missing > 1) continue;
            RackPayloads.Card card = new RackPayloads.Card(r.id(), r.result(), missing == 0, Items.AIR, side(r, short_, present));
            (missing == 0 ? ready : shortOne).add(card);
        }
        ready.addAll(shortOne);
        return ready;
    }

    /** Opens the rack on the table at {@code pos} for this player. */
    public static void open(ServerPlayer player, BlockPos pos, List<WorkshopRecipes.Recipe> options, List<IItemHandler> sources) {
        ToClient.send(player, new RackPayloads.Cards(pos, cards(options, sources)));
        com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:board", "rack", com.cybersicilian.exile_core.hints.HintTip.Where.of(player.level().getBlockState(pos), pos));
    }

    /** What goes in, in rows of three, each with its count and the short ones in shade; then what comes out. */
    private static BoardSide side(WorkshopRecipes.Recipe r, boolean[] short_, Set<Item> present) {
        List<BoardSide.Cell> cells = new ArrayList<>();
        for (int k = 0; k < r.ingredients().size(); k++) {
            WorkshopRecipes.Ingredient ing = r.ingredients().get(k);
            cells.add(BoardSide.cell(kinds(ing), ing.count(), present::contains, !short_[k]));
        }
        return BoardSide.listed(cells, r.results());
    }

    /** The kinds an ingredient takes: its item, or its tag's members. */
    private static ItemStack[] kinds(WorkshopRecipes.Ingredient ing) {
        if (ing.item() != null) return new ItemStack[]{new ItemStack(ing.item())};
        if (ing.tag() == null) return new ItemStack[0];
        return BuiltInRegistries.ITEM.getTag(ing.tag())
                .map(set -> set.stream().limit(BoardSide.MOST_OPTIONS * 8L).map(ItemStack::new).toArray(ItemStack[]::new))
                .orElse(new ItemStack[0]);
    }

    /** Every kind anywhere in the sources. */
    private static Set<Item> present(List<IItemHandler> sources) {
        Set<Item> out = new HashSet<>();
        for (IItemHandler h : sources) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) out.add(s.getItem());
            }
        }
        return out;
    }
}
