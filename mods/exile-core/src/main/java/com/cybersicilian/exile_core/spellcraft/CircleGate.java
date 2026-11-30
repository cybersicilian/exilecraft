package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.Circles;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Circles in the world (docs/progression/spellcraft.md, Circles; the rule is {@link Circles}): Channeling sets the
 * highest circle a player can cast and Arcana the highest they can write. One circle over is allowed (overreach, which
 * may surge once its slice lands); further is refused, with a line on the action bar. Every mod adapter asks here, so
 * the steps live in one place.
 */
public final class CircleGate {
    private CircleGate() {}

    /** Whether {@code p} can cast a spell of {@code circle}; tells them why not when they can't. */
    public static boolean mayCast(ServerPlayer p, int circle) {
        return allowed(p, circle, Skill.CHANNELING, "cast");
    }

    /** Whether {@code p} can write a spell of {@code circle} onto a card, page or parchment. */
    public static boolean mayWrite(ServerPlayer p, int circle) {
        return allowed(p, circle, Skill.ARCANA, "write");
    }

    /** {@code p}'s reach for a spell of {@code circle} by {@code skill}, without telling them anything. */
    public static Circles.Reach reach(ServerPlayer p, int circle, Skill skill) {
        return Circles.reach(circle, Circles.capAt(ExileSkills.level(p, skill)));
    }

    private static boolean allowed(ServerPlayer p, int circle, Skill skill, String verb) {
        if (p.isCreative() || reach(p, circle, skill) != Circles.Reach.BEYOND) return true;
        int cap = Circles.capAt(ExileSkills.level(p, skill));
        p.displayClientMessage(Component.translatable("exile_core.spellcraft.beyond_" + verb, circle, cap), true);
        return false;
    }
}
