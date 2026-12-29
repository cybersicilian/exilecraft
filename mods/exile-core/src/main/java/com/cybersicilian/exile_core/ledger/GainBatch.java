package com.cybersicilian.exile_core.ledger;

import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.function.Consumer;

/** Presentation only. XP, sharing and triggers have already run for every award.
 * Preserve the latest row order, split held/paid transitions and never merge across a level banner. */
final class GainBatch {
    final UUID character;
    private final LinkedHashMap<String, Ledger.Gain> rows = new LinkedHashMap<>();

    GainBatch(UUID character) { this.character = character; }

    void add(Ledger.Gain gain, Consumer<Ledger.Gain> send) {
        var old = rows.get(gain.skill());
        if (gain.leveled() || old != null && (old.held() != gain.held() || old.level() != gain.level()
                || old.amount() > Long.MAX_VALUE - gain.amount())) {
            flush(send);
            old = null;
        }
        if (gain.leveled()) {
            send.accept(gain);
            return;
        }
        long amount = old == null ? gain.amount() : old.amount() + gain.amount();
        rows.putLast(gain.skill(), old == null ? gain : new Ledger.Gain(gain.skill(), gain.area(), amount,
                gain.level(), gain.fraction(), gain.multiplier(), false, gain.held()));
    }

    void flush(Consumer<Ledger.Gain> send) {
        rows.values().forEach(send);
        rows.clear();
    }
}
