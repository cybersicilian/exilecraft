package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import net.minecraft.server.level.ServerPlayer;

/** A school’s Act governs binding. Found pages can be cast directly. */
public final class CircleGate {
    private CircleGate() {}

    /**
     * Whether {@code p} may bind words of {@code school} into a book (#121): only once their act has opened it
     * ({@link School#openAct}, the player's act from their advancements). A found scroll of a later school still casts
     * from the scroll; binding it waits. A refusal is the vessel's "no" cue, not words.
     */
    public static boolean mayBind(ServerPlayer p, School school) {
        if (p.isCreative() || school.openAct() <= Acts.of(p)) return true;
        Cue.no(p, Why.UNSKILLED);
        return false;
    }
}
