package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.world.RefusalNotes;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.progress.Progress;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * The Wayfinder's verb ({@code exile_commons:guide}), their Help button: names your next step. A town's refusal comes
 * first (the first one outstanding, as the refusing resident put it); else the next node of your current act's
 * advancement tab ({@link Progress#next}), its title and description, holding up its icon.
 */
final class Guide implements Verb {
    @Override
    public Component press(Context c) {
        SettlementData data = SettlementData.get(c.player().server);
        List<SettlementData.Refusal> refusals = data.refusals(Characters.id(c.player()));
        if (!refusals.isEmpty()) {
            SettlementData.Refusal r = refusals.get(0);
            String town = data.town(r.town()).map(t -> t.settlement.name).orElse("Town");
            return Component.translatable("exile_commons.verb.guide.step", Component.literal(town + " — service"),
                    Component.translatable("exile_commons.refusal.waiting_for", RefusalNotes.waitingFor(c.player().server, r)));
        }
        return Progress.next(c.player()).map(next -> {
            if (!next.icon().isEmpty()) Cue.show(c.player(), c.entity().blockPosition().above(2), next.icon().copy());
            return (Component) Component.translatable("exile_commons.verb.guide.step", next.title(), next.description());
        }).orElseGet(() -> Component.translatable("exile_commons.verb.guide.none"));
    }
}
