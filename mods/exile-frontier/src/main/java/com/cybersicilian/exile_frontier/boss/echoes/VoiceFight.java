package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The First Voice's fight (docs/bosses/21-echoes.md § The First Voice; #3111). The Voice floats on a slow circle round
 * the well with its answers ({@link VoiceAnswerEntity}) at equal turns from it: three at 90° in phase 1, seven at 45°
 * from phase 2. Every action begins with the Voice's flare; the answer one turn clockwise begins the same action 15
 * ticks later (10 from phase 2), and so on round, each turned with its place. Only the Voice can be hurt: the verb is
 * <b>strike the first voice</b>.
 *
 * <ul>
 *   <li><b>Plate Clap</b> (20-tick tell): a 60° wedge 10 long before each figure; 25%, knockback 2.</li>
 *   <li><b>Chime Rods</b> (15): six rods in a line 2 to 12 out; each rings 30 ticks after it lands, radius 1.5; 20%.</li>
 *   <li><b>Sung Line</b> (25): a 1-wide beam 30 long from each figure, for 10 ticks; 30%.</li>
 *   <li><b>The Round</b> (phase 2 on): each next figure does the next kind in the cycle Clap, Rods, Line.</li>
 *   <li><b>Converge</b> (phase 2 on): every figure glides to the well over 60 ticks (40 in phase 3) and they burst
 *   there; 40% inside radius 6.</li>
 *   <li><b>Voice Swap</b>: each 7% lost (5% in phase 3) or 600 ticks, all fold (40 ticks, untargetable) and stand
 *   again in the same places, the Voice in any of them.</li>
 * </ul>
 * Not yet (#3111's remainder): the sounding boards and their cover, the Hall of Voices, the Bare Hall's closer circle,
 * Crossed Lines.
 */
final class VoiceFight {
    enum Kind { CLAP, RODS, LINE }

    static final int FOLD = 40, SWAP_IDLE = 600, CLAP_TELL = 20, ROD_TELL = 15, ROD_RING = 30, LINE_TELL = 25, LINE_FIRE = 10;
    static final double R_MIN = 6.0, R_MAX = 14.0, CLAP_LEN = 10.0, CLAP_HALF = 30.0, ROD_R = 1.5, LINE_LEN = 30.0,
            LINE_HALF = 0.5, CONVERGE_R = 6.0;
    static final float CLAP = 0.25F, RODS = 0.20F, LINE = 0.30F, CONVERGE = 0.40F, SWAP_SHARE = 0.07F, SWAP_SHARE_LATE = 0.05F;

    /** One figure's action, queued to begin at {@code at} ticks: its kind, its slot, and the Voice's bearing then. */
    private record Step(int at, Kind kind, int slot, double bearing) {
    }

    /** A blow waiting to land: where, how wide, at what tick. */
    private record Pending(int at, Kind kind, Vec3 from, double bearing, Set<UUID> struck) {
    }

    private final EchoEntity voice;
    private final List<VoiceAnswerEntity> answers = new ArrayList<>();
    private @Nullable Vec3 well;
    private int slot, clock, actionClock, swapIdle, folded = -1, converge = -1;
    private double turn;
    private float swapFrom = -1.0F;
    private final List<Step> steps = new ArrayList<>();
    private final List<Pending> pending = new ArrayList<>();

    VoiceFight(EchoEntity voice) {
        this.voice = voice;
    }

    private int slots() {
        return voice.phase() >= 2 ? 8 : 4;
    }

    private int gap() {
        return voice.phase() >= 2 ? 10 : 15;
    }

    boolean folded() {
        return folded >= 0;
    }

    void tick(ServerLevel level) {
        if (well == null) well = voice.position();
        if (swapFrom < 0.0F) swapFrom = voice.getHealth();
        answers.removeIf(a -> a.isRemoved());
        while (answers.size() < slots() - 1) {
            VoiceAnswerEntity a = FrontierRegistries.VOICE_ANSWER.get().create(level);
            if (a == null) break;
            a.moveTo(voice.position());
            level.addFreshEntity(a);
            answers.add(a);
        }
        clock++;
        turn += 0.6; // the slow circle, degrees a tick
        place();
        if (folded >= 0) {
            if (++folded >= FOLD) unfold(level);
            return;
        }
        runSteps(level);
        runPending(level);
        if (converge >= 0) {
            tickConverge(level);
            return;
        }
        List<Player> players = voice.players();
        if (players.isEmpty()) return;
        float lost = (swapFrom - voice.getHealth()) / voice.getMaxHealth();
        if (lost >= (voice.phase() >= 3 ? SWAP_SHARE_LATE : SWAP_SHARE) || ++swapIdle >= SWAP_IDLE) {
            swap(level);
            return;
        }
        int every = voice.phase() >= 3 ? 80 : voice.phase() >= 2 ? 90 : 70;
        if (++actionClock < every || !steps.isEmpty() || !pending.isEmpty()) return;
        actionClock = 0;
        Player target = players.get(voice.getRandom().nextInt(players.size()));
        if (voice.phase() >= 2 && voice.getRandom().nextInt(4) == 0) startConverge(level);
        else begin(level, target, voice.phase() >= 2 && voice.getRandom().nextBoolean());
    }

    // ---- places ----

    private double radius() {
        return R_MIN + (R_MAX - R_MIN) * (0.5 + 0.5 * Math.sin(Math.toRadians(clock * 0.3)));
    }

    /** Slot {@code i}'s point on the circle; slot {@link #slot} is the Voice's. */
    private Vec3 at(int i) {
        double a = Math.toRadians(turn + i * 360.0 / slots());
        return well.add(Math.cos(a) * radius(), 0.0, Math.sin(a) * radius());
    }

    private float facing(Vec3 at) {
        return (float) (Mth.atan2(well.z - at.z, well.x - at.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private void place() {
        if (converge >= 0) return;
        Vec3 v = at(slot);
        voice.setPos(v.x, v.y, v.z);
        int k = 0;
        for (int i = 0; i < slots() && k < answers.size(); i++) {
            if (i == slot) continue;
            Vec3 p = at(i);
            answers.get(k++).stand(p, facing(p));
        }
    }

    /** The figure in slot {@code i}: the Voice itself, or the answer standing there. */
    private void act(int i, String clip) {
        if (i == slot) {
            voice.act(clip);
            return;
        }
        int k = i < slot ? i : i - 1;
        if (k < answers.size()) answers.get(k).act(clip);
    }

    // ---- actions ----

    /** The Voice flares at {@code target}; the answers follow clockwise, each turned with its place. */
    private void begin(ServerLevel level, Player target, boolean round) {
        Vec3 v = at(slot);
        double bearing = Math.atan2(target.getZ() - v.z, target.getX() - v.x) - Math.toRadians(turn + slot * 360.0 / slots());
        Kind[] kinds = Kind.values();
        Kind first = kinds[voice.getRandom().nextInt(kinds.length)];
        for (int n = 0; n < slots(); n++) {
            int i = Math.floorMod(slot - n, slots()); // clockwise from the Voice
            Kind kind = round ? kinds[(first.ordinal() + n) % kinds.length] : first;
            steps.add(new Step(clock + n * gap(), kind, i, bearing));
        }
        BossSound.play(level, v, "boss.first_voice.voice", 2.5F, 1.0F);
    }

    private void runSteps(ServerLevel level) {
        for (int k = steps.size() - 1; k >= 0; k--) {
            Step s = steps.get(k);
            if (s.at() > clock) continue;
            steps.remove(k);
            Vec3 from = at(s.slot());
            double bearing = s.bearing() + Math.toRadians(turn + s.slot() * 360.0 / slots());
            act(s.slot(), "voice");
            level.sendParticles(EchoesRig.fx(EchoesRig.P_RING), from.x, from.y + 0.2, from.z, 12, 0.6, 0.0, 0.6, 0.02);
            switch (s.kind()) {
                case CLAP -> {
                    act(s.slot(), "clap");
                    pending.add(new Pending(clock + CLAP_TELL, Kind.CLAP, from, bearing, new HashSet<>()));
                }
                case RODS -> {
                    act(s.slot(), "rod_fling");
                    pending.add(new Pending(clock + ROD_TELL + ROD_RING, Kind.RODS, from, bearing, new HashSet<>()));
                }
                case LINE -> {
                    act(s.slot(), "sing_line");
                    pending.add(new Pending(clock + LINE_TELL, Kind.LINE, from, bearing, new HashSet<>()));
                }
            }
        }
    }

    private void runPending(ServerLevel level) {
        for (int k = pending.size() - 1; k >= 0; k--) {
            Pending p = pending.get(k);
            Vec3 dir = new Vec3(Math.cos(p.bearing()), 0.0, Math.sin(p.bearing()));
            int left = p.at() - clock;
            if (left > 0) {
                if (left % 4 == 0) draw(level, p, dir);
                continue;
            }
            switch (p.kind()) {
                case CLAP -> {
                    for (Player pl : voice.players()) {
                        if (inWedge(pl.position(), p.from(), dir) && p.struck().add(pl.getUUID())) {
                            if (voice.strike(pl, "first_voice_clap", CLAP)) {
                                pl.knockback(2.0, -dir.x, -dir.z);
                                pl.hurtMarked = true;
                            }
                        }
                    }
                    BossSound.play(level, p.from(), "boss.first_voice.clap", 2.0F, 1.0F);
                    pending.remove(k);
                }
                case RODS -> {
                    for (int r = 0; r < 6; r++) {
                        Vec3 rod = p.from().add(dir.scale(2.0 + r * 2.0));
                        level.sendParticles(EchoesRig.fx(EchoesRig.P_SPARK), rod.x, rod.y + 0.5, rod.z, 10, 0.4, 0.4, 0.4, 0.05);
                        for (Player pl : voice.players()) {
                            if (flat(pl.position(), rod) <= ROD_R && p.struck().add(pl.getUUID())) voice.strike(pl, "first_voice_rods", RODS);
                        }
                    }
                    BossSound.play(level, p.from(), "boss.first_voice.rods", 2.0F, 1.2F);
                    pending.remove(k);
                }
                case LINE -> {
                    for (double d = 0.0; d <= LINE_LEN; d += 1.0) {
                        Vec3 q = p.from().add(dir.scale(d));
                        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), q.x, q.y + 1.5, q.z, 1, 0.1, 0.1, 0.1, 0.0);
                    }
                    for (Player pl : voice.players()) {
                        if (onLine(pl.position(), p.from(), dir) && p.struck().add(pl.getUUID())) voice.strike(pl, "first_voice_line", LINE);
                    }
                    if (left <= -LINE_FIRE) pending.remove(k);
                }
            }
        }
    }

    private void draw(ServerLevel level, Pending p, Vec3 dir) {
        ParticleOptions fx = EchoesRig.fx(EchoesRig.P_MOTE);
        switch (p.kind()) {
            case CLAP -> {
                for (double a = -CLAP_HALF; a <= CLAP_HALF; a += 10.0) {
                    Vec3 edge = rotate(dir, Math.toRadians(a)).scale(CLAP_LEN);
                    level.sendParticles(fx, p.from().x + edge.x, p.from().y + 0.1, p.from().z + edge.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            case RODS -> {
                for (int r = 0; r < 6; r++) {
                    Vec3 rod = p.from().add(dir.scale(2.0 + r * 2.0));
                    level.sendParticles(fx, rod.x, rod.y + 0.1, rod.z, 2, 0.2, 0.0, 0.2, 0.0);
                }
            }
            case LINE -> {
                for (double d = 1.0; d <= LINE_LEN; d += 2.0) {
                    Vec3 q = p.from().add(dir.scale(d));
                    level.sendParticles(fx, q.x, q.y + 0.1, q.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    private static Vec3 rotate(Vec3 v, double a) {
        return new Vec3(v.x * Math.cos(a) - v.z * Math.sin(a), 0.0, v.x * Math.sin(a) + v.z * Math.cos(a));
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static boolean inWedge(Vec3 p, Vec3 from, Vec3 dir) {
        Vec3 off = new Vec3(p.x - from.x, 0.0, p.z - from.z);
        double d = off.length();
        if (d > CLAP_LEN || d < 1.0E-3) return d < 1.0E-3;
        return Math.toDegrees(Math.acos(Mth.clamp(off.dot(dir) / d, -1.0, 1.0))) <= CLAP_HALF;
    }

    private static boolean onLine(Vec3 p, Vec3 from, Vec3 dir) {
        double ox = p.x - from.x, oz = p.z - from.z;
        double along = ox * dir.x + oz * dir.z, side = Math.abs(ox * dir.z - oz * dir.x);
        return along >= 0.0 && along <= LINE_LEN && side <= LINE_HALF + 0.3;
    }

    // ---- Converge ----

    private void startConverge(ServerLevel level) {
        converge = 0;
        BossSound.play(level, well, "boss.first_voice.converge", 3.0F, 0.8F);
        voice.act("glide");
        answers.forEach(a -> a.act("glide"));
    }

    private void tickConverge(ServerLevel level) {
        int glide = voice.phase() >= 3 ? 40 : 60;
        converge++;
        double t = Math.min(1.0, (double) converge / glide);
        for (int i = 0; i < slots(); i++) {
            Vec3 p = at(i).lerp(well, t);
            if (i == slot) voice.setPos(p.x, p.y, p.z);
            else {
                int k = i < slot ? i : i - 1;
                if (k < answers.size()) answers.get(k).stand(p, facing(at(i)));
            }
        }
        if (converge % 4 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2.0 * i / 24;
                level.sendParticles(EchoesRig.fx(EchoesRig.P_RING), well.x + Math.cos(a) * CONVERGE_R, well.y + 0.1,
                        well.z + Math.sin(a) * CONVERGE_R, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        if (converge < glide) return;
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), well.x, well.y + 1.0, well.z, 80, 2.0, 1.0, 2.0, 0.2);
        BossSound.play(level, well, "boss.first_voice.converge", 4.0F, 1.4F);
        for (Player p : voice.players()) if (flat(p.position(), well) <= CONVERGE_R) voice.strike(p, "first_voice_converge", CONVERGE);
        converge = -1;
    }

    // ---- Voice Swap ----

    private void swap(ServerLevel level) {
        folded = 0;
        swapIdle = 0;
        steps.clear();
        pending.clear();
        voice.act("fold");
        answers.forEach(a -> {
            a.act("fold");
            a.fold(true);
        });
        BossSound.play(level, voice.position(), "boss.first_voice.swap", 3.0F, 1.0F);
    }

    private void unfold(ServerLevel level) {
        folded = -1;
        slot = voice.getRandom().nextInt(slots());
        swapFrom = voice.getHealth();
        answers.forEach(a -> a.fold(false));
        place();
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), well.x, well.y + 1.0, well.z, 30, 1.0, 1.0, 1.0, 0.1);
    }

    /** The answers gone with it (death, a reset, an unload). */
    void clear() {
        answers.forEach(a -> a.discard());
        answers.clear();
        steps.clear();
        pending.clear();
    }

    void save(CompoundTag tag) {
        if (well != null) {
            tag.putDouble("VoiceWellX", well.x);
            tag.putDouble("VoiceWellY", well.y);
            tag.putDouble("VoiceWellZ", well.z);
        }
    }

    void load(CompoundTag tag) {
        if (tag.contains("VoiceWellX")) well = new Vec3(tag.getDouble("VoiceWellX"), tag.getDouble("VoiceWellY"), tag.getDouble("VoiceWellZ"));
    }
}
