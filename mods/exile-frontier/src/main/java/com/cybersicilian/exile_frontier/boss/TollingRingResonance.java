package com.cybersicilian.exile_frontier.boss;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The loose bells' part in the Peal (plan 01, phase 2 and Dissonant, #3097):
 * <ul>
 *   <li><b>Sympathy.</b> Through each toll's 20-tick draw every loose bell's lip glows; when the toll lands (and its
 *       echo) each rings too, in a {@link #SYMPATHY_RADIUS}-block sphere. Jumping doesn't save you, distance does.</li>
 *   <li><b>The Falter.</b> When the last loose bell falls the Ring drops low and limp for {@link #FALTER_TICKS}: no
 *       attacks, no shield. In Dissonant, when the two late bells fall too, a second Falter of {@link #SECOND_FALTER}.</li>
 *   <li><b>Chords</b> (Dissonant phase 3). Two loose bells stop and a dotted line draws between them at knee height over
 *       {@link #CHORD_DRAW} ticks, then holds solid for {@link #CHORD_HOLD}. Jump it or go round. One at a time.</li>
 * </ul>
 */
final class TollingRingResonance {
    static final double SYMPATHY_RADIUS = 3.0;
    /** Sympathy's and a chord's hit: half a toll (15% to the toll's 30%). */
    static final float SHARE = 0.5F;
    static final int FALTER_TICKS = 100;
    static final int SECOND_FALTER = 60;
    static final int CHORD_DRAW = 20;
    static final int CHORD_HOLD = 100;
    /** Ticks between one chord fading and the next starting. */
    static final int CHORD_GAP = 140;
    static final double CHORD_MOST = 10.0;
    /** Knee height over the ground under each bell. */
    static final double CHORD_Y = 0.5;

    private final TollingRingEntity ring;
    private final TollingRingSorties sorties;
    private boolean wereRinging;
    private int falterLeft;
    private int falters;
    @Nullable
    private TollingBellEntity chordA, chordB;
    private Vec3 chordFrom = Vec3.ZERO, chordTo = Vec3.ZERO;
    private int chordTicks;
    private int nextChord = CHORD_GAP;
    private final Set<UUID> cut = new HashSet<>();

    TollingRingResonance(TollingRingEntity ring, TollingRingSorties sorties) {
        this.ring = ring;
        this.sorties = sorties;
    }

    /**
     * One server tick. {@code drawing}: a toll is told and not yet struck (Sympathy's glow); {@code hour}: the Last
     * Hour has its turn, which no Falter interrupts. Returns true while it falters.
     */
    boolean tick(ServerLevel level, boolean drawing, boolean hour) {
        List<TollingBellEntity> loose = sorties.loose();
        boolean ringing = !loose.isEmpty();
        if (wereRinging && !ringing && ring.phase() >= 2 && !hour) falter(level);
        wereRinging = ringing;
        if (drawing && level.getGameTime() % 2 == 0) {
            for (TollingBellEntity b : loose) {
                level.sendParticles(TollingRingEntity.FX.get("mark"), b.getX(), b.getY() + 0.1, b.getZ(), 3, 0.35, 0.05,
                        0.35, 0.0);
            }
        }
        chord(level, loose, hour);
        if (falterLeft > 0) {
            falterLeft--;
            if (falterLeft % 10 == 0) {
                level.sendParticles(TollingRingEntity.FX.get("spark"), ring.getX(), ring.getY() + 0.5, ring.getZ(), 6,
                        0.8, 0.3, 0.8, 0.02);
            }
            return true;
        }
        return false;
    }

    boolean faltering() {
        return falterLeft > 0;
    }

    private void falter(ServerLevel level) {
        falterLeft = falters++ == 0 ? FALTER_TICKS : SECOND_FALTER;
        ring.playSound(SoundEvents.BELL_RESONATE, 4.0F, 0.35F); // its cracked hum (stand-in for `falter`)
        ring.playSound(SoundEvents.ANVIL_LAND, 1.5F, 0.5F);
        BossImpact.shake(level, ring.position(), 24.0, 0.25F, 12);
    }

    /** A toll (or its echo) lands: every loose bell rings with it, catching whoever stands within reach. */
    void sympathy(ServerLevel level) {
        for (TollingBellEntity b : sorties.loose()) {
            Vec3 at = b.position().add(0.0, b.getBbHeight() / 2.0, 0.0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, b.getSoundSource(), 2.0F, 1.3F);
            level.sendParticles(TollingRingEntity.FX.get("peal"), at.x, at.y, at.z, 24, 1.2, 1.2, 1.2, 0.05);
            for (Player p : ring.playersInReach()) {
                if (p.getBoundingBox().getCenter().distanceTo(at) <= SYMPATHY_RADIUS) {
                    p.hurt(TollingRingNotes.damage(ring, "sympathy"), TollingRingNotes.DAMAGE * SHARE);
                }
            }
        }
    }

    /** Dissonant's chord: picks two free loose bells, draws the line, holds it, cuts whoever is in it. */
    private void chord(ServerLevel level, List<TollingBellEntity> loose, boolean hour) {
        if (chordA == null) {
            if (ring.phase() < 3 || hour || faltering() || --nextChord > 0) return;
            for (TollingBellEntity a : loose) {
                for (TollingBellEntity b : loose) {
                    if (a == b || !a.freeForChord() || !b.freeForChord()) continue;
                    Vec3 from = floor(level, a), to = floor(level, b);
                    if (from.distanceTo(to) > CHORD_MOST || from.distanceTo(to) < 2.0) continue;
                    chordA = a;
                    chordB = b;
                    chordFrom = from;
                    chordTo = to;
                    chordTicks = 0;
                    cut.clear();
                    a.chord(CHORD_DRAW + CHORD_HOLD);
                    b.chord(CHORD_DRAW + CHORD_HOLD);
                    level.playSound(null, a.getX(), a.getY(), a.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                            a.getSoundSource(), 2.0F, 0.8F);
                    return;
                }
            }
            nextChord = 20; // none free: look again in a second
            return;
        }
        chordTicks++;
        boolean broken = !chordA.isAlive() || !chordB.isAlive() || !chordA.chording() || !chordB.chording();
        if (broken || chordTicks > CHORD_DRAW + CHORD_HOLD) {
            chordA = chordB = null;
            nextChord = CHORD_GAP;
            return;
        }
        double drawn = Math.min(1.0, chordTicks / (double) CHORD_DRAW);
        if (chordTicks % 2 == 0) {
            int dots = (int) Math.ceil(chordFrom.distanceTo(chordTo) * 2.0 * drawn);
            for (int i = 0; i <= dots; i++) { // dotted while it draws, every half block once it holds
                if (drawn < 1.0 && i % 2 == 1) continue;
                Vec3 at = chordFrom.lerp(chordTo, dots == 0 ? 0.0 : drawn * i / dots);
                level.sendParticles(TollingRingEntity.FX.get("line"), at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        if (drawn < 1.0) return;
        for (Player p : ring.playersInReach()) {
            if (cut.contains(p.getUUID()) || !across(p)) continue;
            cut.add(p.getUUID());
            p.hurt(TollingRingNotes.damage(ring, "chord"), TollingRingNotes.DAMAGE * SHARE);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, p.getSoundSource(),
                    1.5F, 1.2F);
        }
    }

    /** Whether {@code p}'s body crosses the chord: within half a block of the line, the line between feet and head. */
    private boolean across(Player p) {
        Vec3 a = chordFrom, ab = chordTo.subtract(chordFrom);
        double len2 = ab.x * ab.x + ab.z * ab.z;
        double t = len2 < 1.0E-6 ? 0.0 : Math.max(0.0, Math.min(1.0, ((p.getX() - a.x) * ab.x + (p.getZ() - a.z) * ab.z) / len2));
        Vec3 near = a.add(ab.scale(t));
        double dx = p.getX() - near.x, dz = p.getZ() - near.z;
        return dx * dx + dz * dz <= 0.25 && p.getY() < near.y && p.getY() + p.getBbHeight() > near.y;
    }

    /** Knee height over the ground under {@code bell}. */
    private static Vec3 floor(ServerLevel level, TollingBellEntity bell) {
        int y = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bell.blockPosition()).getY();
        return new Vec3(bell.getX(), Math.min(y, bell.getY()) + CHORD_Y, bell.getZ());
    }
}
