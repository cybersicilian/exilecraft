package com.cybersicilian.exile_core.pickpocket;

import static com.cybersicilian.exile.rules.pickpocket.PickpocketRules.*;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.Sight;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Who caught a lift, and what follows (#1430). The mark notices the thief by {@link Sight#noticed} (nothing while
 * {@link Shadowing Shadow} blinds them); every bystander {@link Sight#witnesses} lists rolls the same odds. Players
 * never count as witnesses: the server is co-op.
 *
 * <p>Any catch is reported to the law, {@code CrimeAccess.report} with a {@link CrimeKind#PICKPOCKET} crime and the
 * witnesses' UUIDs (a plant takes nothing and is not reported). Caught by the mark itself, the lift fails and, as the
 * skill says, they hold a grudge: a hostile turns on the thief, and every {@link Pickpocket.Grudge} a mod adds hears it, scaled by
 * the skill's {@code grudge_caught} bonus (Exile Commons sours a townsperson's relationship). Innocent Face talks one
 * such catch a day away: no grudge, no report.
 *
 * @param byMark    the mark caught it
 * @param witnesses who saw: the mark first when it did, then bystanders
 */
record Caught(boolean byMark, List<UUID> witnesses) {
    static final List<Pickpocket.Grudge> GRUDGES = new CopyOnWriteArrayList<>();
    static final String INNOCENT_KEY = "exile_pickpocket_innocent";

    static Caught judge(ServerLevel level, ServerPlayer p, LivingEntity v, int skill) {
        Sight sight = ExileServices.sight();
        double noticed = Shadowing.blind(p, v, level.getGameTime()) ? 0 : sight.noticed(v, p);
        boolean byMark = caught(noticed, skill, Pickpocket.rolls.getAsDouble());
        List<UUID> seen = new ArrayList<>();
        if (byMark) seen.add(v.getUUID());
        for (LivingEntity e : sight.witnesses(level, p, WITNESS_RADIUS)) {
            if (e == v || e instanceof Player) continue;
            if (caught(sight.noticed(e, p), skill, Pickpocket.rolls.getAsDouble())) seen.add(e.getUUID());
        }
        return new Caught(byMark, List.copyOf(seen));
    }

    /**
     * The chance {@link #judge} would find nobody catching a lift now: the same watchers and the same odds, as one
     * figure ({@link PickpocketRules#cleanChance}).
     */
    static double clean(ServerLevel level, ServerPlayer p, LivingEntity v, int skill) {
        Sight sight = ExileServices.sight();
        double mark = Shadowing.blind(p, v, level.getGameTime()) ? 0 : sight.noticed(v, p);
        List<Double> others = new ArrayList<>();
        for (LivingEntity e : sight.witnesses(level, p, WITNESS_RADIUS)) {
            if (e != v && !(e instanceof Player)) others.add(sight.noticed(e, p));
        }
        return PickpocketRules.cleanChance(mark, others, skill);
    }

    /** What follows: Innocent Face, the report, the grudge, the mark's cry. */
    void follow(ServerLevel level, ServerPlayer p, LivingEntity v, boolean plant, long value) {
        if (witnesses.isEmpty()) return;
        if (byMark && innocentFace(level, p)) {
            Cue.say(v, Component.translatableWithFallback("exile_core.pickpocket.innocent", "Oh! Pardon me, friend."));
            return;
        }
        if (!plant) ExileServices.crimes().report(level, v.blockPosition(),
                Crime.of(CrimeKind.PICKPOCKET, Characters.id(p), Characters.idOf(v), value), witnesses);
        if (!byMark) return;
        Cue.say(v, Component.translatableWithFallback("exile_core.pickpocket.caught", "Thief!"));
        double weight = grudgeWeight(ExileSkills.bonus(p, PickpocketRules.SKILL + ".grudge_caught"));
        if (v instanceof Mob m && v instanceof Enemy) m.setTarget(p);
        for (Pickpocket.Grudge g : GRUDGES) g.hold(level, v, p, weight);
    }

    /** Spends today's Innocent Face if the thief has the node and it is ready. */
    private static boolean innocentFace(ServerLevel level, ServerPlayer p) {
        if (!ExileSkills.has(p, INNOCENT_FACE)) return false;
        long now = level.getGameTime();
        var data = p.getPersistentData();
        long last = data.contains(INNOCENT_KEY) ? data.getLong(INNOCENT_KEY) : -1;
        if (!innocentReady(last, now)) return false;
        data.putLong(INNOCENT_KEY, now);
        return true;
    }
}
