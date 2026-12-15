package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Octave, at 30% (docs/bosses/19-prism-choir.md, "The Octave" and "The memorable moment", #3101): every bell still
 * singing turns to its inner mirror and the light spins each of those mirrors 1 to 3 steps off home; after
 * {@link PrismChoirRig#OCTAVE_TICKS} the beams fire for 30. Each bell whose beam comes home shatters, 6 ticks apart
 * round the ring; the rest survive to sing Solos in phase 3. The hoop breaks either way; if every beam came home the
 * heart falls stunned for {@link #STUN} ticks.
 */
final class PrismChoirOctave {
    static final int STUN = 100, CASCADE_STEP = 6;

    private final PrismChoirEntity choir;
    private final PrismBelfry belfry;
    private final ChoirBeams beams;
    private final int[] cracks;
    private boolean started, done;
    private int out;
    private final List<Integer> returned = new ArrayList<>();
    private final List<Integer> survivors = new ArrayList<>();
    private int cascade = -1;

    PrismChoirOctave(PrismChoirEntity choir, PrismBelfry belfry, ChoirBeams beams, int[] cracks) {
        this.choir = choir;
        this.belfry = belfry;
        this.beams = beams;
        this.cracks = cracks;
    }

    boolean running() {
        return started && !done;
    }

    boolean done() {
        return done;
    }

    /**
     * For tests: the beams it started are taken down and it is told how each of its {@code out} bells ended, the first
     * {@code home} of them returned. The cascade and the hoop's break then run as in a fight.
     */
    void settleForTest(ServerLevel level, int home) {
        beams.stopAll(level);
        int bells = out;
        for (int bell = 0; bell < bells; bell++) {
            ChoirBeams.Beam beam = new ChoirBeams.Beam(ChoirBeams.Kind.OCTAVE, bell, PrismBelfry.TINTS[bell], null, null,
                    PrismChoirSong.HYMN, PrismChoirRig.OCTAVE_TICKS, PrismChoirSong.HOLD, 0, choir.position());
            beam.returned = bell < home;
            ended(level, beam);
        }
    }

    /** The bells left singing after it: they sing Solos in phase 3. */
    List<Integer> survivors() {
        return survivors;
    }

    void start(ServerLevel level) {
        if (started) return;
        started = true;
        beams.stopAll(level);
        choir.act(PrismChoirRig.Act.OCTAVE);
        BossSound.play(level, choir.position(), PrismChoirRig.S_HYMN, 4.0F, 0.5F);
        // Hollow, once it has learned (#3454): the mirrors farthest from anyone are knocked furthest off home.
        int[] far = null;
        if (choir.song().singsFar()) {
            List<Vec3> players = level.getEntitiesOfClass(Player.class, choir.getBoundingBox().inflate(PrismChoirEntity.FIGHT, 12.0,
                    PrismChoirEntity.FIGHT), p -> !p.isSpectator() && !p.isCreative() && p.isAlive()).stream().map(Player::position).toList();
            if (!players.isEmpty()) far = PrismChoirSong.octaveSteps(belfry.inner().stream().map(Vec3::atCenterOf).toList(), players);
        }
        for (int bell = 0; bell < PrismChoirRig.BELL_COUNT; bell++) {
            if (cracks[bell] >= 2 || choir.bellGone(bell) || bell >= belfry.inner().size()) continue;
            BlockPos mirror = belfry.inner().get(bell);
            belfry.knock(level, mirror, far != null ? far[bell] : 1 + choir.getRandom().nextInt(3));
            beams.start(new ChoirBeams.Beam(ChoirBeams.Kind.OCTAVE, bell, PrismBelfry.TINTS[bell], mirror, null,
                    PrismChoirSong.HYMN, PrismChoirRig.OCTAVE_TICKS, PrismChoirSong.HOLD, 0, belfry.pane(mirror)));
            out++;
        }
        if (out == 0) cascade = 0; // every bell already silent: the hoop breaks at once
    }

    void ended(ServerLevel level, ChoirBeams.Beam beam) {
        if (beam.returned) returned.add(beam.bell);
        else if (beam.bell >= 0) survivors.add(beam.bell);
        if (--out <= 0 && cascade < 0) cascade = 0;
    }

    /** The cascade: each returned bell bursts in turn round the ring, then the hoop breaks. */
    void tick(ServerLevel level) {
        if (cascade < 0) return;
        int step = cascade++;
        if (step % CASCADE_STEP == 0 && step / CASCADE_STEP < returned.size()) {
            int bell = returned.get(step / CASCADE_STEP);
            choir.crack(bell, true);
            BossSound.play(level, choir.position(), PrismChoirRig.S_SHATTER, 3.0F, 1.6F - 0.1F * (step / CASCADE_STEP));
        }
        if (step >= returned.size() * CASCADE_STEP) {
            done = true;
            BossSound.play(level, choir.position(), PrismChoirRig.S_TOLL, 4.0F, 0.5F); // the last note: the first boss's toll
            choir.breakHoop(survivors.isEmpty() && !returned.isEmpty() ? STUN : 0);
        }
    }

    void save(CompoundTag tag) {
        tag.putBoolean("OctaveDone", done);
        tag.putIntArray("Survivors", survivors.stream().mapToInt(Integer::intValue).toArray());
    }

    void load(CompoundTag tag) {
        done = tag.getBoolean("OctaveDone");
        started = done;
        survivors.clear();
        for (int b : tag.getIntArray("Survivors")) survivors.add(b);
    }
}
