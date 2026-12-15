package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The First Voice's fight (docs/bosses/21-echoes.md § The First Voice; #3111). The Voice floats on a slow circle round
 * the well with its answers ({@link VoiceAnswerEntity}) at equal turns from it: three at 90° before the Hall of Voices,
 * seven at 45° after it (three still against one player; eleven at 6-tick steps for eight). Every action begins with
 * the Voice's flare; the answer one turn clockwise begins the same action 15 ticks later (10 with eight figures), and so
 * on round, each turned with its place. Only the Voice can be hurt: the verb is <b>strike the first voice</b>.
 *
 * <ul>
 *   <li><b>Plate Clap</b> (20-tick tell): a 60° wedge 10 long before each figure; 25%, knockback 2.</li>
 *   <li><b>Chime Rods</b> (15): six rods in a line 2 to 12 out; each rings 30 ticks after it lands, radius 1.5; 20%.</li>
 *   <li><b>Sung Line</b> (25): a 1-wide beam from each figure, 30 long or to a sounding board, for 10 ticks; 30%.</li>
 *   <li><b>The Hall of Voices</b> (phase 2 begins): {@link HallOfVoices}; then the diagonal boards fall.</li>
 *   <li><b>The Round</b> (after the Hall): each next figure does the next kind in the cycle Clap, Rods, Line.
 *   <b>Converge</b>: every figure glides to the well over 60 ticks (40 after the Bare Hall) and they burst there; 40%
 *   inside radius 6.</li>
 *   <li><b>The Bare Hall</b> (phase 3 begins): every figure folds for 40 ticks, the last boards fall, and they stand
 *   again on a circle of radius 6 to 10. Then <b>Crossed Lines</b>: every figure in turn sings a line through the one
 *   spot where a player stood at the Voice's flare.</li>
 *   <li><b>Voice Swap</b>: each 7% lost (5% after the Bare Hall) or 600 ticks, all fold (40 ticks, untargetable) and
 *   stand again in the same places, the Voice in any of them.</li>
 * </ul>
 * Dissonant's Two Voices (after the Bare Hall): two figures half a ring apart are real, each the start of its own
 * clockwise round, hurt from one pool. Hollow: three players striking the Voice within 40 ticks make it swap at once.
 */
final class VoiceFight {
    enum Kind { CLAP, RODS, LINE }

    static final int FOLD = 40, SWAP_IDLE = 600, CLAP_TELL = 20, ROD_TELL = 15, ROD_RING = 30, LINE_TELL = 25, LINE_FIRE = 10,
            CROWD = 3, CROWD_TICKS = 40;
    static final double R_MIN = 6.0, R_MAX = 14.0, R_NEAR = 10.0, CLAP_LEN = 10.0, CLAP_HALF = 30.0, ROD_R = 1.5,
            LINE_LEN = 30.0, LINE_HALF = 0.5, CONVERGE_R = 6.0, DRIFT = 0.6;
    static final float CLAP = 0.25F, RODS = 0.20F, LINE = 0.30F, CONVERGE = 0.40F, SWAP_SHARE = 0.07F, SWAP_SHARE_LATE = 0.05F,
            STRUCK_HIT = 2.0F;

    /** One figure's action, queued to begin at {@code at} ticks: its kind, its slot, and the Voice's bearing or the one spot. */
    private record Step(int at, Kind kind, int slot, double bearing, @Nullable Vec3 spot) {
    }

    /** A blow waiting to land: its kind, where from, which way, how far, at what tick. */
    private record Pending(int at, Kind kind, Vec3 from, double bearing, double len, Set<UUID> struck) {
    }

    private final EchoEntity voice;
    private final List<VoiceAnswerEntity> answers = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private final List<Pending> pending = new ArrayList<>();
    private final Map<UUID, Long> hits = new HashMap<>();
    private Vec3 well = Vec3.ZERO;
    private int slot, count = 4, clock, actionClock, swapIdle, folded = -1, foldFor = FOLD, converge = -1, struck;
    private double turn, fixed = -1.0;
    private float swapFrom = -1.0F;
    private boolean two, bare, crowded;
    private @Nullable HallOfVoices hall;

    VoiceFight(EchoEntity voice) {
        this.voice = voice;
    }

    boolean folded() {
        return folded >= 0;
    }

    /** What a blow on the Voice does: twice as much while it lies Struck. */
    float taken(float amount) {
        return struck > 0 ? amount * STRUCK_HIT : amount;
    }

    int slot() {
        return slot;
    }

    int count() {
        return count;
    }

    private int gap() {
        return count >= 12 ? 6 : count >= 8 ? 10 : 15;
    }

    /** The figures that stand after the Hall for {@code players}: eight, four alone, twelve for eight. */
    private static int figures(int stage, int players) {
        return stage < 2 || players <= 1 ? 4 : players >= 8 ? 12 : 8;
    }

    void tick(ServerLevel level) {
        EchoShard shard = voice.shard();
        well = shard.well();
        if (swapFrom < 0.0F) swapFrom = voice.getHealth();
        if (struck > 0) struck--;
        muster(level);
        clock++;
        if (hall == null) turn += DRIFT; // the slow circle, degrees a tick
        place();
        List<Player> players = voice.arena().standing();
        if (hall != null) {
            if (!hall.tick(level, players)) return;
            boolean silenced = hall.silenced();
            hall = null;
            fixed = -1.0;
            shard.setStage(level, 2);
            resize(level, figures(2, players.size()), voice.getRandom().nextInt(figures(2, players.size())));
            swapFrom = voice.getHealth();
            if (silenced) {
                struck = HallOfVoices.STRUCK;
                voice.act(EchoesRig.STAGGER);
            }
            return;
        }
        if (folded >= 0) {
            if (++folded >= foldFor) unfold(level, players);
            return;
        }
        runSteps(level);
        runPending(level, players);
        if (converge >= 0) {
            tickConverge(level, players);
            return;
        }
        if (players.isEmpty()) return;
        int stage = shard.stage();
        if (voice.phase() > stage) { // a scene is due: it waits for the round already begun
            if (!steps.isEmpty() || !pending.isEmpty()) return;
            if (stage < 2) {
                hall = new HallOfVoices(voice, this, players.size());
            } else {
                bare = true;
                fold(level, FOLD);
            }
            return;
        }
        if (struck > 0) return;
        float lost = (swapFrom - voice.getHealth()) / voice.getMaxHealth();
        if (crowded || lost >= (stage >= 3 ? SWAP_SHARE_LATE : SWAP_SHARE) || ++swapIdle >= SWAP_IDLE) {
            crowded = false;
            fold(level, FOLD);
            return;
        }
        int every = stage >= 3 ? 80 : stage >= 2 ? 90 : 70;
        if (++actionClock < every || !steps.isEmpty() || !pending.isEmpty()) return;
        actionClock = 0;
        Player target = players.get(voice.getRandom().nextInt(players.size()));
        int pick = voice.getRandom().nextInt(4);
        if (stage >= 3) {
            switch (pick) {
                case 0 -> begin(level, target, true, null, null);
                case 1 -> begin(level, target, false, Kind.LINE, target.position()); // Crossed Lines
                case 2 -> startConverge(level);
                default -> begin(level, target, false, Kind.RODS, null);
            }
        } else if (stage >= 2 && pick == 0) {
            startConverge(level);
        } else {
            begin(level, target, stage >= 2 && pick <= 2, null, null);
        }
    }

    // ---- the figures and their places ----

    /** Keeps {@link #count} - 1 answers standing: more are called out, extras shatter into light. */
    private void muster(ServerLevel level) {
        answers.removeIf(a -> a.isRemoved());
        while (answers.size() < count - 1) {
            VoiceAnswerEntity a = FrontierRegistries.VOICE_ANSWER.get().create(level);
            if (a == null) break;
            a.moveTo(voice.position());
            a.owner(voice);
            level.addFreshEntity(a);
            answers.add(a);
        }
        while (answers.size() > count - 1) {
            VoiceAnswerEntity a = answers.remove(answers.size() - 1);
            level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), a.getX(), a.getY() + 2.5, a.getZ(), 20, 0.4, 1.2, 0.4, 0.08);
            a.discard();
        }
        int other = two ? (slot + count / 2) % count : -1;
        for (int k = 0; k < answers.size(); k++) answers.get(k).real((k < slot ? k : k + 1) == other);
    }

    /** {@code figures} stand in the ring, the Voice in slot {@code at}. */
    void resize(ServerLevel level, int figures, int at) {
        count = figures;
        slot = Mth.clamp(at, 0, figures - 1);
        two = count >= 8 && voice.shard().stage() >= 3 && Resonance.dissonant(level.getServer());
        steps.clear();
        pending.clear();
        muster(level);
        place();
    }

    /** The ring stands still at {@code radius} (the Hall), or drifts again for a negative one. */
    void hold(double radius) {
        fixed = radius;
    }

    private double radius() {
        if (fixed >= 0.0) return fixed;
        double far = voice.shard().stage() >= 3 ? R_NEAR : R_MAX;
        return R_MIN + (far - R_MIN) * (0.5 + 0.5 * Math.sin(Math.toRadians(clock * 0.3)));
    }

    /** Slot {@code i}'s point on the circle; slot {@link #slot} is the Voice's. */
    Vec3 at(int i) {
        double a = Math.toRadians(turn + i * 360.0 / count);
        return well.add(Math.cos(a) * radius(), 0.0, Math.sin(a) * radius());
    }

    private float facing(Vec3 at) {
        return (float) (Mth.atan2(well.z - at.z, well.x - at.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private void place() {
        if (converge >= 0) return;
        Vec3 v = at(slot);
        voice.setPos(v.x, v.y, v.z);
        voice.setYRot(facing(v));
        voice.setYBodyRot(facing(v));
        int k = 0;
        for (int i = 0; i < count && k < answers.size(); i++) {
            if (i == slot) continue;
            Vec3 p = at(i);
            answers.get(k++).stand(p, facing(p));
        }
    }

    /** The figure in slot {@code i}: the Voice itself, or the answer standing there. */
    void act(int i, String clip) {
        if (i == slot) {
            voice.act(clip);
            return;
        }
        int k = i < slot ? i : i - 1;
        if (k < answers.size()) answers.get(k).act(clip);
    }

    /** Slot {@code i} flares: the head, and a ring of light from its feet. */
    void flare(ServerLevel level, int i) {
        Vec3 from = at(i);
        act(i, "voice");
        level.sendParticles(EchoesRig.fx(EchoesRig.P_RING), from.x, from.y + 0.2, from.z, 12, 0.6, 0.0, 0.6, 0.02);
    }

    // ---- what blows on it and its answers do ----

    /** A player's blow landed on the Voice: the Hall falls silent, Last Word lets go, and Hollow counts the crowd. */
    void struckBy(ServerLevel level, Player by) {
        if (hall != null) hall.silence(level);
        voice.finisher().free(); // Last Word's way out is the Voice's verb: the first voice was struck
        if (!Resonance.hollow(level.getServer())) return;
        long now = level.getGameTime();
        hits.put(by.getUUID(), now);
        hits.values().removeIf(t -> now - t > CROWD_TICKS);
        if (hits.size() >= CROWD && folded < 0 && hall == null) {
            hits.clear();
            crowded = true;
        }
    }

    /** A blow rang hollow on an answer. */
    void hollow(ServerLevel level) {
        if (hall != null) hall.hollow(level);
    }

    // ---- actions ----

    /**
     * The Voice flares at {@code target}; the answers follow clockwise, each turned with its place. {@code round} cycles
     * the kinds figure by figure; {@code only} fixes one kind; {@code spot} aims every figure at one place (Crossed
     * Lines). With Two Voices each real figure starts its own half of the ring, but Crossed Lines run the whole of it.
     */
    private void begin(ServerLevel level, Player target, boolean round, @Nullable Kind only, @Nullable Vec3 spot) {
        Vec3 v = at(slot);
        double bearing = Math.atan2(target.getZ() - v.z, target.getX() - v.x) - Math.toRadians(turn + slot * 360.0 / count);
        Kind[] kinds = Kind.values();
        Kind first = only != null ? only : kinds[voice.getRandom().nextInt(kinds.length)];
        int voices = two && spot == null ? 2 : 1, each = count / voices;
        for (int w = 0; w < voices; w++) {
            int start = (slot + w * count / 2) % count;
            for (int n = 0; n < each; n++) {
                int i = Math.floorMod(start - n, count); // clockwise from its Voice
                Kind kind = round ? kinds[(first.ordinal() + n) % kinds.length] : first;
                steps.add(new Step(clock + n * gap(), kind, i, bearing, spot));
            }
        }
        BossSound.play(level, v, "boss.first_voice.voice", 2.5F, 1.0F);
    }

    private void runSteps(ServerLevel level) {
        for (int k = steps.size() - 1; k >= 0; k--) {
            Step s = steps.get(k);
            if (s.at() > clock) continue;
            steps.remove(k);
            Vec3 from = at(s.slot());
            double bearing = s.spot() != null ? Math.atan2(s.spot().z - from.z, s.spot().x - from.x)
                    : s.bearing() + Math.toRadians(turn + s.slot() * 360.0 / count);
            flare(level, s.slot());
            switch (s.kind()) {
                case CLAP -> {
                    act(s.slot(), "clap");
                    pending.add(new Pending(clock + CLAP_TELL, Kind.CLAP, from, bearing, CLAP_LEN, new HashSet<>()));
                }
                case RODS -> {
                    act(s.slot(), "rod_fling");
                    pending.add(new Pending(clock + ROD_TELL + ROD_RING, Kind.RODS, from, bearing, 12.0, new HashSet<>()));
                }
                case LINE -> {
                    act(s.slot(), "sing_line");
                    double len = EchoShard.boardStop(from.x - well.x, from.z - well.z, Math.cos(bearing), Math.sin(bearing),
                            LINE_LEN, voice.shard().boards());
                    pending.add(new Pending(clock + LINE_TELL, Kind.LINE, from, bearing, len, new HashSet<>()));
                }
            }
        }
    }

    /** A Plate Clap from {@code from} along {@code bearing}, queued with its tell (the Hall's wrong ending claps inward). */
    void clap(Vec3 from, double bearing) {
        pending.add(new Pending(clock + CLAP_TELL, Kind.CLAP, from, bearing, CLAP_LEN, new HashSet<>()));
    }

    boolean quiet() {
        return steps.isEmpty() && pending.isEmpty();
    }

    /** The blows still waiting land on their ticks (the Hall runs them too). */
    void runPending(ServerLevel level, List<Player> players) {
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
                    for (Player pl : players) {
                        if (inWedge(pl.position(), p.from(), dir) && p.struck().add(pl.getUUID())
                                && voice.strike(pl, "first_voice_clap", CLAP)) {
                            pl.knockback(0.8, -dir.x, -dir.z); // about 2 blocks
                            pl.hurtMarked = true;
                        }
                    }
                    BossSound.play(level, p.from(), "boss.first_voice.clap", 2.0F, 1.0F);
                    pending.remove(k);
                }
                case RODS -> {
                    for (int r = 0; r < 6; r++) {
                        Vec3 rod = p.from().add(dir.scale(2.0 + r * 2.0));
                        level.sendParticles(EchoesRig.fx(EchoesRig.P_SPARK), rod.x, rod.y + 0.5, rod.z, 10, 0.4, 0.4, 0.4, 0.05);
                        for (Player pl : players) {
                            if (flat(pl.position(), rod) <= ROD_R && p.struck().add(pl.getUUID())) voice.strike(pl, "first_voice_rods", RODS);
                        }
                    }
                    BossSound.play(level, p.from(), "boss.first_voice.rods", 2.0F, 1.2F);
                    pending.remove(k);
                }
                case LINE -> {
                    if (left == 0) BossSound.play(level, p.from(), "boss.first_voice.line", 2.0F, 1.0F);
                    for (double d = 0.0; d <= p.len(); d += 1.0) {
                        Vec3 q = p.from().add(dir.scale(d));
                        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), q.x, q.y + 1.5, q.z, 1, 0.1, 0.1, 0.1, 0.0);
                    }
                    for (Player pl : players) {
                        if (onLine(pl.position(), p.from(), dir, p.len()) && p.struck().add(pl.getUUID())) voice.strike(pl, "first_voice_line", LINE);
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
                for (double d = 2.0; d < CLAP_LEN; d += 2.0) {
                    for (double a : new double[]{-CLAP_HALF, CLAP_HALF}) {
                        Vec3 side = rotate(dir, Math.toRadians(a)).scale(d);
                        level.sendParticles(fx, p.from().x + side.x, p.from().y + 0.1, p.from().z + side.z, 1, 0.0, 0.0, 0.0, 0.0);
                    }
                }
            }
            case RODS -> {
                for (int r = 0; r < 6; r++) {
                    Vec3 rod = p.from().add(dir.scale(2.0 + r * 2.0));
                    level.sendParticles(fx, rod.x, rod.y + 0.1, rod.z, 2, 0.2, 0.0, 0.2, 0.0);
                }
            }
            case LINE -> {
                for (double d = 1.0; d <= p.len(); d += 2.0) {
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

    /** Whether {@code p} is in the 60° wedge {@link #CLAP_LEN} long from {@code from} along {@code dir}. */
    static boolean inWedge(Vec3 p, Vec3 from, Vec3 dir) {
        Vec3 off = new Vec3(p.x - from.x, 0.0, p.z - from.z);
        double d = off.length();
        if (d > CLAP_LEN || d < 1.0E-3) return d < 1.0E-3;
        return Math.toDegrees(Math.acos(Mth.clamp(off.dot(dir) / d, -1.0, 1.0))) <= CLAP_HALF;
    }

    /** Whether {@code p} is on the 1-wide line {@code len} long from {@code from} along {@code dir}. */
    static boolean onLine(Vec3 p, Vec3 from, Vec3 dir, double len) {
        double ox = p.x - from.x, oz = p.z - from.z;
        double along = ox * dir.x + oz * dir.z, side = Math.abs(ox * dir.z - oz * dir.x);
        return along >= 0.0 && along <= len && side <= LINE_HALF + 0.3;
    }

    // ---- Converge ----

    private void startConverge(ServerLevel level) {
        converge = 0;
        BossSound.play(level, well, "boss.first_voice.converge", 3.0F, 0.8F);
        flare(level, slot);
        voice.act("glide");
        answers.forEach(a -> a.act("glide"));
    }

    private void tickConverge(ServerLevel level, List<Player> players) {
        int glide = voice.shard().stage() >= 3 ? 40 : 60;
        converge++;
        double t = Math.min(1.0, (double) converge / glide);
        for (int i = 0; i < count; i++) {
            Vec3 p = at(i).lerp(well, t);
            if (i == slot) voice.setPos(p.x, p.y, p.z);
            else {
                int k = i < slot ? i : i - 1;
                if (k < answers.size()) answers.get(k).stand(p, facing(at(i)));
            }
            for (Player pl : players) { // a gliding figure pushes you aside, without damage
                Vec3 off = new Vec3(pl.getX() - p.x, 0.0, pl.getZ() - p.z);
                if (off.lengthSqr() < 1.0 && off.lengthSqr() > 1.0E-4 && Math.abs(pl.getY() - p.y) < 3.0) {
                    off = off.normalize().scale(0.25);
                    pl.push(off.x, 0.0, off.z);
                    pl.hurtMarked = true;
                }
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
        for (Player p : players) if (flat(p.position(), well) <= CONVERGE_R) voice.strike(p, "first_voice_converge", CONVERGE);
        converge = -1;
    }

    // ---- Voice Swap, and the Bare Hall's fold ----

    private void fold(ServerLevel level, int ticks) {
        folded = 0;
        foldFor = ticks;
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

    private void unfold(ServerLevel level, List<Player> players) {
        folded = -1;
        if (bare) { // the Bare Hall: the last boards fall, and they stand again closer in
            bare = false;
            voice.shard().setStage(level, 3);
        }
        swapFrom = voice.getHealth();
        int figures = figures(voice.shard().stage(), players.size());
        resize(level, figures, voice.getRandom().nextInt(figures));
        answers.forEach(a -> a.fold(false));
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), well.x, well.y + 1.0, well.z, 30, 1.0, 1.0, 1.0, 0.1);
    }

    /** Nobody is in the fight: the round is dropped and the figures stand as they were. */
    void standDown() {
        steps.clear();
        pending.clear();
        converge = -1;
        if (hall != null) {
            hall = null;
            fixed = -1.0;
            count = figures(voice.shard().stage(), 4);
            slot = Math.min(slot, count - 1);
        }
        if (folded >= 0) {
            folded = -1;
            bare = false;
            answers.forEach(a -> a.fold(false));
        }
    }

    /** The answers gone with it (death, a reset, an unload). */
    void clear() {
        answers.forEach(a -> a.discard());
        answers.clear();
        steps.clear();
        pending.clear();
    }
}
