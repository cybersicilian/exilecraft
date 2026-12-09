package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.resident.LodgingNetwork;
import com.cybersicilian.exile_commons.resident.Lodgings;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A lodger's board, stood up beside them in the Wake Hall's lodge ({@link Lodgings}): a card for every town, those with
 * a free bedroom for them lit and first, nearest first, each showing its free beds; a dark card says on hover what the
 * town lacks. Pick a lit one and they move in there. Searchable by name, as every board is.
 */
public final class LodgingBoard extends WorldBoard {
    private final LodgingNetwork.Board board;

    private LodgingBoard(LodgingNetwork.Board board) {
        super(board.at(), Look.RACK);
        this.board = board;
    }

    public static void open(LodgingNetwork.Board board) {
        WorldBoards.open(new LodgingBoard(board));
    }

    private Lodgings.Choice at(int i) {
        return board.towns().get(i);
    }

    @Override
    protected int size() { return board.towns().size(); }

    @Override
    protected ItemStack item(int i) { return new ItemStack(at(i).open() ? Items.RED_BED : Items.LIGHT_GRAY_BED); }

    @Override
    protected boolean lit(int i) { return at(i).open(); }

    @Override
    protected String figure(int i) { return Integer.toString(at(i).beds()); }

    @Override
    protected Component name(int i) {
        Lodgings.Choice c = at(i);
        return c.open() ? Component.literal(c.name())
                : Component.translatable("exile_commons.lodging.dark", c.name(), Component.translatable(c.lacks()));
    }

    @Override
    protected String words(int i) { return at(i).name(); }

    @Override
    protected boolean pick(int i, boolean many) {
        if (!lit(i)) return true;
        PacketDistributor.sendToServer(new LodgingNetwork.Place(board.lodger(), at(i).town()));
        return false;
    }

    @Override
    protected SoundEvent pickSound() { return SoundEvents.BUNDLE_DROP_CONTENTS; }
}
