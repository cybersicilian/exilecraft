package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.ui.board.BoardSide;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The rack of recipe cards standing on a station: the cards it can make now, lit, then the ones one ingredient short,
 * in shade. Pointing at a card ghosts its ingredients on the stump's grid; using it lays them out there, where the
 * work happens (sneaking, as many sets as you can afford), and holds up its slip beside the rack: what goes in, what is
 * short in shade, what comes out. It folds away once something is laid out.
 */
final class CardRack extends WorldBoard {
    private final List<RackPayloads.Card> cards;

    CardRack(RackPayloads.Cards msg) {
        super(msg.pos(), Look.RACK);
        this.cards = msg.cards();
    }

    @Override
    protected int size() { return cards.size(); }

    @Override
    protected ItemStack item(int i) { return cards.get(i).result(); }

    @Override
    protected boolean lit(int i) { return cards.get(i).ready(); }

    @Override
    protected String figure(int i) {
        int n = cards.get(i).result().getCount();
        return n > 1 ? String.valueOf(n) : "";
    }

    @Override
    protected BoardSide side(int i) { return cards.get(i).side(); }

    @Override
    protected void pointed(int i) { StumpGhost.show(pos(), i < 0 ? null : cards.get(i)); }

    @Override
    protected boolean pick(int i, boolean many) {
        RackPayloads.Card card = cards.get(i);
        PacketDistributor.sendToServer(new RackPayloads.Pick(pos(), card.recipe(), many, card.kind()));
        return false;
    }

    @Override
    protected boolean done(Level level) {
        BlockPos at = pos();
        return level.getBlockEntity(at) instanceof CraftingStumpBlockEntity stump && !stump.result().isEmpty();
    }

    @Override
    protected float behind() { return 0.36f; }

    @Override
    protected boolean legs() { return true; }
}
