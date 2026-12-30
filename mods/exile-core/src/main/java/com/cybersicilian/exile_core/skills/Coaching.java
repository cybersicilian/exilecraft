package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.OddJobsWaveSixPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile_core.adrenaline.Adrenaline;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Private reports follow the specific coach, foe and nearby party, never a permanent tag on a creature. */
public final class Coaching {
    private Coaching() {}

    static void init() {
        add("coaching.told_you_so", "a visible enemy and your party", "Call out a foe. If it hurts a nearby ally in the next ten seconds, you both recover stamina.",
                c -> c.mob instanceof Enemy && !c.mob.isAlliedTo(c.p) && c.p.hasLineOfSight(c.mob)
                        && !active(c.p, "callGap") && !team(c.p, 16).isEmpty(), c -> call(c.p, c.mob));
        add("coaching.hype", "an empty hand and nearby allies", "Cheer to speed up party members within eight blocks and build adrenaline when enabled. Wait thirty seconds between cheers.",
                c -> c.h.isEmpty() && !active(c.p, "cheer") && !team(c.p, 8).isEmpty(), c -> cheer(c.p));
        ServerPerkTicks.add(e -> watch((ServerPlayer)e.getEntity()));
    }

    private static List<ServerPlayer> team(ServerPlayer p, double reach) {
        return Fellows.partyNear(p, p.position(), reach).stream().filter(ally -> ally != p && ally.isAlive()).toList();
    }

    static boolean practiceWeapon(ServerPlayer p) {
        var hand = p.getMainHandItem();
        return hand.is(Items.WOODEN_SWORD) || hand.is(Items.WOODEN_AXE);
    }

    private static boolean call(ServerPlayer p, Mob foe) {
        if (!ready(p, "callGap", 200)) return false;
        state(p).putUUID("called", foe.getUUID());
        start(p, "watchCall", 200);
        for (var ally : team(p, 16)) Cue.mark(ally, foe.blockPosition());
        Cue.mark(p, foe.blockPosition());
        return true;
    }

    static void hit(ServerPlayer ally, LivingEntity attacker) {
        for (var coach : team(ally, 16)) {
            if (!active(coach, "watchCall") || !has(coach, TOLD_YOU_SO)) continue;
            var d = state(coach);
            if (!d.hasUUID("called") || !d.getUUID("called").equals(attacker.getUUID())) continue;
            d.remove("called");
            d.remove("watchCall");
            for (var p : List.of(coach, ally)) {
                Stamina.restore(p, 10);
                Adrenaline.rally(p, .5F);
                Cue.mark(p, attacker.blockPosition());
            }
            break;
        }
    }

    private static boolean cheer(ServerPlayer p) {
        var party = team(p, 8);
        if (party.isEmpty() || !ready(p, "cheer", 600)) return false;
        sound(p, SoundEvents.PLAYER_LEVELUP, 1);
        for (var ally : party) {
            fx(ally, MobEffects.MOVEMENT_SPEED, 120);
            Adrenaline.rally(ally, 1/3f);
        }
        return true;
    }

    private static Mob watching(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(24));
        Mob found = null;
        double distance = 24 * 24;
        for (Mob m : near(p, Mob.class, 24)) {
            if (!(m instanceof Enemy) || m.isAlliedTo(p)) continue;
            var hit = m.getBoundingBox().inflate(.25).clip(eye, end);
            if (hit.isEmpty() || hit.get().distanceToSqr(eye) >= distance || !p.hasLineOfSight(m)) continue;
            distance = hit.get().distanceToSqr(eye);
            found = m;
        }
        return found;
    }

    private static void watch(ServerPlayer p) {
        if (p.tickCount % 4 != 0 || !p.isAlive() || p.isSpectator()) return;
        boolean scout = has(p, SCOUTING_REPORT), warn = has(p, READ_THE_PLAY), guard = has(p, CHAMPIONSHIP_SEASON);
        if (!scout && !warn && !guard) return;
        var d = state(p);
        Mob foe = watching(p);
        long now = p.level().getGameTime();
        if (foe == null) { d.remove("coachFoe"); return; }
        if (!d.hasUUID("coachFoe") || !foe.getUUID().equals(d.getUUID("coachFoe")) || now - d.getLong("coachSeen") != 4) {
            d.putUUID("coachFoe", foe.getUUID());
            d.putLong("coachSince", now);
        }
        d.putLong("coachSeen", now);
        long held = now - d.getLong("coachSince");
        if (guard && held >= 20) start(p, "coachGuard", 8);
        if (scout && held >= 60 && (held-60) % 100 == 0) {
            String part = ObservationPerks.part(foe).map(s -> " · " + s.replace('_', ' ')).orElse("");
            var line = foe.getDisplayName().copy().append(part + " · " + (int)Math.ceil(foe.getHealth()) + " HP · "
                    + foe.getArmorValue() + " armour");
            report(p, foe, line);
        }
        if (warn && foe.getTarget() instanceof ServerPlayer mark && (mark == p || Fellows.sameParty(p, mark))
                && mark.distanceToSqr(p) <= 256 && ObservationPerks.windingUp(mark, foe)
                && ready(p, "playWarning", 30)) {
            var line = foe.getDisplayName().copy().append(" → ").append(mark.getDisplayName());
            report(p, mark, line);
        }
    }

    private static void report(ServerPlayer p, LivingEntity at, Component line) {
        Cue.mark(p, at.blockPosition());
        p.displayClientMessage(line, true);
        for (var ally : team(p, 16)) {
            Cue.mark(ally, at.blockPosition());
            ally.displayClientMessage(line, true);
        }
    }

    /** Keep the actual stagger and charge-interruption paths from firing while someone is coaching. */
    public static boolean protectedCharge(LivingEntity target) {
        if (!(target instanceof ServerPlayer ally) || !ally.isAlive()) return false;
        for (var coach : team(ally, 16)) {
            if (active(coach, "coachGuard") && has(coach, CHAMPIONSHIP_SEASON)) return true;
        }
        return false;
    }
}
