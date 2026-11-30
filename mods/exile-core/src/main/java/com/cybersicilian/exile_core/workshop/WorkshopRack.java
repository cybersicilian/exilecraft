package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The recipe-card rack on a workshop's table (docs/workshops-in-the-world.md, #1157): the stump's rack screen and
 * messages ({@code crafting/RackPayloads}), with a workshop's recipes as its cards. Lit cards can be made in this room
 * now from the worker's inventory, the <i>in</i> crates and the room's storage; dimmed ones are one ingredient short.
 * A pick comes back to the table as a {@link com.cybersicilian.exile_core.crafting.RackHost} and starts the batch.
 * It replaces stepping through ghosts one right-click at a time.
 */
public final class WorkshopRack {
    private WorkshopRack() {}

    /** The cards for these recipes: ready ones first, then those one ingredient short. */
    public static List<RackPayloads.Card> cards(List<WorkshopRecipes.Recipe> options, List<IItemHandler> sources) {
        List<RackPayloads.Card> ready = new ArrayList<>(), shortOne = new ArrayList<>();
        for (WorkshopRecipes.Recipe r : options) {
            int missing = WorkshopCraft.missing(r, sources);
            if (missing == 0) ready.add(new RackPayloads.Card(r.id(), r.result(), true, Items.AIR));
            else if (missing == 1) shortOne.add(new RackPayloads.Card(r.id(), r.result(), false, Items.AIR));
        }
        ready.addAll(shortOne);
        return ready;
    }

    /** Opens the rack on the table at {@code pos} for this player. */
    public static void open(ServerPlayer player, BlockPos pos, List<WorkshopRecipes.Recipe> options, List<IItemHandler> sources) {
        ToClient.send(player, new RackPayloads.Cards(pos, cards(options, sources)));
    }
}
