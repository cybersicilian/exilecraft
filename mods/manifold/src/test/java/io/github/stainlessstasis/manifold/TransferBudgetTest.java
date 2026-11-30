package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.rules.TransferBudget;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TransferBudgetTest {
    @Test
    void refillsByElapsedTicksUpToItsBurst() {
        TransferBudget budget = new TransferBudget(1, 20);
        assertEquals(20, budget.available(0), "starts full");
        budget.spend(0, 20);
        assertEquals(0, budget.available(0));
        assertEquals(0, budget.available(0), "asking twice in one tick adds nothing");
        assertEquals(8, budget.available(8), "a hopper's eight ticks later");
        assertEquals(20, budget.available(1_000), "never more than one burst");
    }

    @Test
    void aTwentyTickStepGetsWhatTwentyLiveTicksGet() {
        TransferBudget live = new TransferBudget(1, 20), measured = new TransferBudget(1, 20);
        live.spend(0, 20);
        measured.spend(0, 20);
        int moved = 0;
        for (long tick = 1; tick <= 20; tick++) {
            int n = live.available(tick);
            live.spend(tick, n);
            moved += n;
        }
        assertEquals(moved, measured.available(20));
    }
}
