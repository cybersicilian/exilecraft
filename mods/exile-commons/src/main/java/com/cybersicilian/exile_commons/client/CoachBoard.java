package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.world.Coaches;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A coach stop's timetable, stood up on the town's road signpost ({@link Coaches}): a card for every town the roads
 * reach, nearest first, with its fare; those the purse can pay are lit. Pick one to pay and ride. Searchable by name,
 * as every board is.
 */
public final class CoachBoard extends WorldBoard {
    private final Coaches.Stop stop;

    private CoachBoard(Coaches.Stop stop) {
        super(stop.sign(), Look.RACK);
        this.stop = stop;
    }

    public static void open(Coaches.Stop stop) {
        WorldBoards.open(new CoachBoard(stop));
    }

    @Override
    protected int size() { return stop.fares().size(); }

    @Override
    protected ItemStack item(int i) { return new ItemStack(Items.SADDLE); }

    @Override
    protected boolean lit(int i) { return stop.fares().get(i).copper() <= stop.purse(); }

    @Override
    protected String figure(int i) { return Coins.format(stop.fares().get(i).copper()); }

    @Override
    protected Component name(int i) { return Component.literal(stop.fares().get(i).name()); }

    @Override
    protected String words(int i) { return stop.fares().get(i).name(); }

    @Override
    protected boolean pick(int i, boolean many) {
        if (!lit(i)) return true;
        PacketDistributor.sendToServer(new Coaches.Ride(stop.sign(), stop.fares().get(i).town(), stop.quote()));
        return false;
    }

    @Override
    protected SoundEvent pickSound() { return SoundEvents.HORSE_SADDLE; }
}
