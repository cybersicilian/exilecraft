package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;

/**
 * Channeling sets reach for a live cast. Inscribing and unravelling use the actual components and
 * the school, book and knowledge checks of the adapter. A player can write for somebody else.
 */
public final class CircleGate {
    private CircleGate() {}

    /** Whether {@code p} can cast a spell of {@code circle}; tells them why not when they can't. */
    public static boolean mayCast(ServerPlayer p, int circle) {
        return allowed(p, circle, Skill.CHANNELING);
    }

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

    /** {@code p}'s reach for a spell of {@code circle} by {@code skill}, without telling them anything. */
    public static Circles.Reach reach(ServerPlayer p, int circle, Skill skill) {
        return Circles.reach(circle, Circles.capAt(ExileSkills.level(p, skill)));
    }

    private static boolean allowed(ServerPlayer p, int circle, Skill skill) {
        // A sentry casts at the circle of whoever laid its deck (#3398); it has no skills of its own.
        if (com.cybersicilian.exile_core.spellcraft.deck.Sentries.is(p)) return com.cybersicilian.exile_core.spellcraft.deck.Sentries.within(circle);
        if (p.isCreative() || reach(p, circle, skill) != Circles.Reach.BEYOND) return true;
        Cue.no(p, Why.UNSKILLED);   // beyond the caster's reach: the vessel's "no", as mayBind
        return false;
    }
}
