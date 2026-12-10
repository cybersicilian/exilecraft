package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.world.MarketBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * The town's prices chalked on its market board ({@link MarketBoard}, #2123): a picture per good with today's price and
 * an arrow against yesterday's; glutted goods hang in shade. Pointing at one writes its price, yesterday's and whether
 * the town is short or glutted. Read only: nothing is taken from it.
 */
public final class MarketSlate extends WorldBoard {
    private final MarketBoard.View view;

    private MarketSlate(MarketBoard.View view) {
        super(view.pos(), Look.TALLY);
        this.view = view;
    }

    public static void open(MarketBoard.View view) {
        WorldBoards.open(new MarketSlate(view));
    }

    @Override
    protected int size() { return view.rows().size(); }

    @Override
    protected ItemStack item(int i) { return view.rows().get(i).icon(); }

    @Override
    protected boolean lit(int i) { return view.rows().get(i).mark() != MarketBoard.Mark.GLUT; }

    @Override
    protected String figure(int i) {
        MarketBoard.Row r = view.rows().get(i);
        String arrow = r.yesterday() < 0 || r.yesterday() == r.copper() ? "" : r.copper() > r.yesterday() ? "↑" : "↓";
        return Coins.format(r.copper()) + arrow;
    }

    @Override
    protected Component name(int i) { return view.rows().get(i).line(); }

    @Override
    protected boolean pick(int i, boolean many) { return true; }

    @Override
    protected SoundEvent pickSound() { return SoundEvents.CALCITE_HIT; }
}
