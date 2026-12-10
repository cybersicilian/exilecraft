package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity.Blow;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichRig.Act;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Dread Lich's attacks (docs/bosses/28-dread-lich.md § Attacks), each a share of an on-band player's health,
 * weighed against Wail of Names (18%, his largest and his attack damage's unit):
 *
 * <ul>
 *   <li><b>Cold Skull</b> (12%): the staff lifts (20 ticks) and a slow homing skull leaves the lantern; any blow strikes
 *   it out of the air ({@link ColdSkull}). Gone with his right arm.</li>
 *   <li><b>Chill</b> (16%): both arms sweep out (24 ticks) and a 100° cold fan spreads before him; it slows for three
 *   seconds. A headstone between him and the player blocks it.</li>
 *   <li><b>Ossuary Rain</b> (phase two on, 14%): four circles marked (30 ticks) and bone falls in them.</li>
 *   <li><b>Wail of Names</b> (phase two on, 18%): his head goes back (28 ticks) and a ring runs out from him along the
 *   ground; a player in the air as it passes is missed.</li>
 * </ul>
 * <b>Raise the Shallow</b> (no blow of its own): the staff and lantern rise (26 ticks) and the dead of two open graves
 * climb out ({@link ShallowDead}); not once the staff is broken.
 */
final class DreadLichAttacks {
    enum Move { SKULL, CHILL, OSSUARY, WAIL, RAISE }

    static final int REST = 36, REST_LATE = 26;
    static final float SKULL = 0.67F, CHILL = 0.89F, OSSUARY = 0.78F, WAIL = 1.0F;
    static final double CHILL_REACH = 9.0, CHILL_HALF = 50.0, OSSUARY_RADIUS = 2.5, OSSUARY_SPREAD = 6.0;
    static final int OSSUARY_CIRCLES = 4, CHILL_SLOW = 60;
    /** The Wail's ring: how fast it runs out (blocks a tick), how thick it is, how far it goes. */
    static final double WAIL_SPEED = 0.5, WAIL_BAND = 0.9, WAIL_REACH = 20.0;

    private final DreadLichEntity lich;
    private int cooldown = 60;
    /** A Wail running: its radius, or negative when none; and who it has already struck. */
    private double wail = -1.0;
    private final Set<UUID> wailed = new HashSet<>();

    DreadLichAttacks(DreadLichEntity lich) {
        this.lich = lich;
    }

    void tick(ServerLevel level) {
        if (lich.busy()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = lich.getTarget();
        if (target == null || !target.isAlive()) return;
        Move move = pick(target);
        cooldown = move != null && perform(level, move, target) ? (lich.phase() >= 3 ? REST_LATE : REST) : 10;
    }

    private @Nullable Move pick(LivingEntity target) {
        double d = lich.distanceTo(target);
        int phase = lich.phase();
        List<Move> deck = new ArrayList<>();
        add(deck, Move.SKULL, DreadLichRig.LIMBS.can(lich.parts(), Act.SKULL_WINDUP.clip) ? (d >= 6.0 ? 3 : 1) : 0);
        add(deck, Move.CHILL, d <= CHILL_REACH ? 3 : 1);
        add(deck, Move.OSSUARY, phase >= 2 ? 2 : 0);
        add(deck, Move.WAIL, phase >= 2 && wail < 0.0 ? 2 : 0);
        add(deck, Move.RAISE, !lich.parts().broken(DreadLichRig.STAFF) && lich.level() instanceof ServerLevel s
                && lich.shallow().can(s, lich.graves()) ? 2 : 0);
        return deck.isEmpty() ? null : deck.get(lich.getRandom().nextInt(deck.size()));
    }

    private static void add(List<Move> deck, Move move, int weight) {
        for (int i = 0; i < weight; i++) deck.add(move);
    }

    private boolean perform(ServerLevel level, Move move, LivingEntity target) {
        return switch (move) {
            case SKULL -> coldSkull(level, target);
            case CHILL -> chill(level, target);
            case OSSUARY -> ossuaryRain(level, target);
            case WAIL -> wailOfNames(level);
            case RAISE -> raiseTheShallow(level);
        };
    }

    private long now() {
        return lich.level().getGameTime();
    }

    // ---- Cold Skull ----

    private boolean coldSkull(ServerLevel level, LivingEntity target) {
        if (!lich.director().admit(target.getUUID(), now(), DreadLichRig.SKULL_TELL)) return false;
        lich.face(target.position());
        lich.act(Act.SKULL_WINDUP);
        lich.windUp(DreadLichRig.SKULL_TELL, null, () -> {
            if (target.isAlive()) ColdSkull.loose(level, lich, lich.lanternAt(), target);
            level.playSound(null, lich.getX(), lich.getY() + 4.0, lich.getZ(), SoundEvents.WITHER_SHOOT,
                    SoundSource.HOSTILE, 1.0F, 1.4F);
        });
        return true;
    }

    // ---- Chill ----

    private boolean chill(ServerLevel level, LivingEntity target) {
        if (!lich.director().admit(null, now(), DreadLichRig.CHILL_TELL)) return false;
        lich.face(target.position());
        Vec3 centre = lich.position();
        GroundArc fan = new GroundArc(centre, lich.getYRot(), 0.5, CHILL_REACH, CHILL_HALF, DreadLichRig.fx(DreadLichRig.P_WISP));
        lich.act(Act.CHILL);
        lich.windUp(DreadLichRig.CHILL_TELL, fan, () -> {
            for (Player p : lich.players(CHILL_REACH + 1.0)) {
                if (!fan.contains(p.position()) || !lich.clearTo(p)) continue;
                if (lich.strike(p, Blow.CHILL, CHILL, p.position().subtract(centre), 0.4)) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CHILL_SLOW, 2));
                }
            }
        });
        return true;
    }

    // ---- Ossuary Rain ----

    private boolean ossuaryRain(ServerLevel level, LivingEntity target) {
        if (!lich.director().admit(null, now(), DreadLichRig.OSSUARY_TELL)) return false;
        List<Player> near = lich.players(DreadLichEntity.PRESENT);
        List<GroundMark> marks = new ArrayList<>(OSSUARY_CIRCLES);
        for (int i = 0; i < OSSUARY_CIRCLES; i++) {
            LivingEntity on = near.isEmpty() ? target : near.get(i % near.size());
            double a = lich.getRandom().nextDouble() * Math.PI * 2.0;
            double r = i < near.size() ? 0.0 : lich.getRandom().nextDouble() * OSSUARY_SPREAD;
            Vec3 at = on.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
            marks.add(new GroundMark(at, OSSUARY_RADIUS, DreadLichRig.fx(DreadLichRig.P_DUST)));
        }
        GroundTell all = (lvl, progress) -> marks.forEach(m -> m.draw(lvl, progress));
        lich.act(Act.OSSUARY);
        lich.windUp(DreadLichRig.OSSUARY_TELL, all, () -> {
            for (GroundMark m : marks) {
                level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), m.at().x, m.at().y + 2.5, m.at().z, 30,
                        OSSUARY_RADIUS * 0.4, 1.2, OSSUARY_RADIUS * 0.4, 0.05);
                level.playSound(null, m.at().x, m.at().y, m.at().z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
                for (Player p : lich.players(DreadLichEntity.PRESENT)) {
                    if (p.position().distanceToSqr(m.at()) <= OSSUARY_RADIUS * OSSUARY_RADIUS) {
                        lich.strike(p, Blow.OSSUARY, OSSUARY, Vec3.ZERO, 0.0);
                    }
                }
            }
        });
        return true;
    }

    // ---- Raise the Shallow ----

    private boolean raiseTheShallow(ServerLevel level) {
        if (!lich.director().admit(null, now(), DreadLichRig.RAISE_TELL)) return false;
        lich.act(Act.RAISE);
        level.playSound(null, lich.getX(), lich.getY() + 4.0, lich.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE,
                2.0F, 0.6F);
        lich.windUp(DreadLichRig.RAISE_TELL, null, () -> {
            if (!lich.parts().broken(DreadLichRig.STAFF)) lich.shallow().raise(level, lich.graves());
        });
        return true;
    }

    // ---- Wail of Names ----

    private boolean wailOfNames(ServerLevel level) {
        if (!lich.director().admit(null, now(), DreadLichRig.WAIL_TELL)) return false;
        lich.act(Act.WAIL);
        lich.windUp(DreadLichRig.WAIL_TELL, new GroundMark(lich.position(), 2.0, DreadLichRig.fx(DreadLichRig.P_WISP)), () -> {
            wail = 0.5;
            wailed.clear();
        });
        return true;
    }

    /** The Wail's ring running out over the ground, a band at a time; a player off the ground as it passes is missed. */
    void tickHazards(ServerLevel level) {
        if (wail < 0.0) return;
        Vec3 c = lich.position();
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2.0 * i / 24.0 + wail;
            level.sendParticles(DreadLichRig.fx(DreadLichRig.P_WISP), c.x + Math.cos(a) * wail, c.y + 0.2,
                    c.z + Math.sin(a) * wail, 1, 0.1, 0.05, 0.1, 0.0);
        }
        for (Player p : lich.players(wail + WAIL_BAND + 1.0)) {
            Vec3 off = p.position().subtract(c);
            double d = Math.sqrt(off.x * off.x + off.z * off.z);
            if (Math.abs(d - wail) > WAIL_BAND || !p.onGround() || !wailed.add(p.getUUID())) continue;
            lich.strike(p, Blow.WAIL, WAIL, off, 0.6);
        }
        wail += WAIL_SPEED;
        if (wail > WAIL_REACH) wail = -1.0;
    }

    void reset() {
        wail = -1.0;
        wailed.clear();
        cooldown = 60;
    }
}
