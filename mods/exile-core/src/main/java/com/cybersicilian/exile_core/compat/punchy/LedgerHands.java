package com.cybersicilian.exile_core.compat.punchy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * The Ledger in hand (#2883): the book is UI, not an item, so the hands show it at its edges. While it is open the
 * condition {@code exile:ledger/open} holds (rules may lower the held item); when it closes, both hands shut the
 * book and lower it ({@code exile_hands_ledger_shut}). Goes through {@link Moves}, so it is silent without Punchy!.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class LedgerHands {
    private LedgerHands() {}

    @SubscribeEvent
    static void opening(ScreenEvent.Opening e) {
        if (e.getNewScreen() instanceof LedgerScreen && !(e.getCurrentScreen() instanceof LedgerScreen)) {
            Moves.condition("ledger/open", true);
            Moves.moment("ledger/open");
        }
    }

    @SubscribeEvent
    static void closing(ScreenEvent.Closing e) {
        if (!(e.getScreen() instanceof LedgerScreen)) return;
        Moves.condition("ledger/open", false);
        Moves.play("hands/ledger_shut");
    }
}
