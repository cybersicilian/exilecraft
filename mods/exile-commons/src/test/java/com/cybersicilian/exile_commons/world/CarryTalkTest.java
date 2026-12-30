package com.cybersicilian.exile_commons.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile_core.purse.BeadText;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class CarryTalkTest {
    private static CarryTransfer.Quote load(int units, int due, long pay) {
        return new CarryTransfer.Quote("minecraft:wheat", "minecraft:overworld", 1, units, due, pay);
    }

    private static String read(Component text) {
        return BeadText.readable(text.getString());
    }

    @Test void partialLoadShowsTheWholeRewardButDoesNotClaimPayment() {
        var quote = load(5, 12, 150);
        assertEquals("Store 5 · 7 left · 1 topaz bead 50 garnet beads at end", read(CarryTalk.offerLine(quote)));
        assertEquals("Stored 5. Bring 7 more for 1 topaz bead 50 garnet beads. Nothing paid yet.",
                read(CarryTalk.receiptLine(quote, 5)));
    }

    @Test void finalLoadUsesTheSameBeadsAsThePurse() {
        var quote = load(7, 7, 150);
        assertEquals("Store 7 · collect 1 topaz bead 50 garnet beads", read(CarryTalk.offerLine(quote)));
        assertEquals("Stored 7. Paid 1 topaz bead 50 garnet beads.", read(CarryTalk.receiptLine(quote, 7)));
    }

    @Test void receiptUsesTheDeliveredQuantityAndTheSmallestBead() {
        var quote = load(2, 2, 1);
        assertEquals("Stored 1. Bring 1 more for 1 garnet bead. Nothing paid yet.",
                read(CarryTalk.receiptLine(quote, 1)));
        assertEquals("Stored 2. Paid 1 garnet bead.", read(CarryTalk.receiptLine(quote, 2)));
    }
}
