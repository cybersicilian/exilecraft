package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Kaplan's Clamp, his third actor (docs/bosses/23-kaplan.md § Attacks; #1942, not compiled): the charcoal burn on his
 * back, and in phase 4 the open fire. It speaks in smoke and coal: its vents glow and hiss, and every landing is a
 * smoking grey circle marked on the deck before anything falls in it. One tell at a time (the director's actor
 * {@link KaplanActors#CLAMP}), on {@link KaplanTells}, so it works while he strides, while he is brought low and while
 * he kneels to the throne.
 * <ul>
 *   <li><b>Vent</b> (phases 1 and 2): {@link #VENT_TELL} ticks, then smoke rolls out in a ring {@link #VENT_IN} to
 *   {@link #VENT_OUT} from his feet: Blindness 3 s and 10%. In phase 2 the yellow smoke stands for {@link #VENT_STAND}
 *   ticks and costs 5% a second.</li>
 *   <li><b>Coal Lob</b>: a vent coughs ({@link #LOB_TELL}) and a circle of radius {@link #LOB_RADIUS} is marked under
 *   the farthest player; the coal flies {@link #LOB_FLIGHT}; 25%, the spot burns 100 ticks, keys within 2 take 30%.
 *   One coal in phase 1, two in phase 2, three after.</li>
 *   <li><b>Belch</b> (from phase 2): the vents roar ({@link #BELCH_TELL}); four circles of radius 3 are marked across
 *   the Span at once and cinders land in them {@link #BELCH_FALL} ticks after the column: 25% each.</li>
 *   <li><b>Charcoal Rain</b> (phase 4): {@link #RAIN_TELL}; six circles of radius 3 across the Span, coals falling in
 *   them over {@link #RAIN_FALL} ticks, 25% each. A pier and the landing are always left clear. In the Last Fall's
 *   stand it rains without pause.</li>
 * </ul>
 * <b>Flared</b> ({@link KaplanSmoke}: a stoker got through): every throw is doubled for 300 ticks. Tells keep their
 * length. The smoke the Vent rolls out is his phase's colour, or brown-black while Flared.
 */
final class KaplanClamp {
    static final int REST = 130, VENT_TELL = 25, VENT_STAND = 60, LOB_TELL = 20, LOB_FLIGHT = 30, LOB_BURN = 100,
            BELCH_TELL = 30, BELCH_FALL = 40, RAIN_TELL = 30, RAIN_FALL = 40;
    static final double VENT_IN = 6.0, VENT_OUT = 18.0, LOB_RADIUS = 4.0, LOB_KEYS = 2.0, CIRCLE = 3.0;
    static final float VENT = 0.10F, LOB = 0.25F, LOB_KEY = 0.30F, CINDER = 0.25F;
    static final int BELCH_CIRCLES = 4, RAIN_CIRCLES = 6;

    private enum Move { VENT, LOB, BELCH, RAIN }

    private final KaplanEntity him;
    private int rest = REST;
    private boolean busy;
    private int turn;

    KaplanClamp(KaplanEntity him) {
        this.him = him;
    }

    boolean busy() {
        return busy;
    }

    void reset() {
        busy = false;
        rest = REST;
    }

    /** Twice as much while Flared. */
    private int thrown(int count) {
        return him.smoke.flared(him) ? count * 2 : count;
    }

    void tick(ServerLevel level) {
        if (busy || --rest > 0 || !him.clampActs()) return;
        List<Player> players = him.actors().players(level);
        if (players.isEmpty()) return;
        Move move = next();
        int tell = switch (move) {
            case VENT -> VENT_TELL;
            case LOB -> LOB_TELL + LOB_FLIGHT;
            case BELCH -> BELCH_TELL + BELCH_FALL;
            case RAIN -> RAIN_TELL + RAIN_FALL;
        };
        // The Clamp's throws fall across the floor, not on one player: nobody's landing cap counts them.
        if (!him.actors().admit(KaplanActors.CLAMP, null, tell)) {
            rest = 10;
            return;
        }
        busy = true;
        turn++;
        switch (move) {
            case VENT -> vent(level);
            case LOB -> lob(level);
            case BELCH -> scatter(level, KaplanBody.Cue.BELCH, BELCH_TELL, BELCH_FALL, thrown(BELCH_CIRCLES), "cinder", "kaplan_belch");
            case RAIN -> scatter(level, KaplanBody.Cue.CHARCOAL_RAIN, RAIN_TELL, RAIN_FALL, thrown(RAIN_CIRCLES), "coal", "kaplan_coal");
        }
    }

    private Move next() {
        if (him.lastStand()) return Move.RAIN;
        Move[] moves = switch (Math.min(4, him.phase())) {
            case 1 -> new Move[] {Move.VENT, Move.LOB};
            case 2 -> new Move[] {Move.VENT, Move.LOB, Move.BELCH};
            case 3 -> new Move[] {Move.BELCH, Move.LOB};
            default -> new Move[] {Move.RAIN, Move.BELCH};
        };
        // Kneeling to the throne, only the fire rains.
        return him.summons().calling() ? Move.RAIN : moves[Math.floorMod(turn, moves.length)];
    }

    private void done() {
        busy = false;
        rest = him.lastStand() ? 20 : REST - 15 * Math.min(4, him.phase());
    }

    private String smoke() {
        if (him.smoke.flared(him)) return "smoke_brown";
        return him.phase() >= 2 ? "smoke_yellow" : "smoke_white";
    }

    // ---- Vent ----

    private void vent(ServerLevel level) {
        Vec3 feet = him.feetAt();
        boolean stands = him.phase() >= 2;
        String fx = smoke();
        KaplanBody.cue(him, KaplanBody.Cue.VENT);
        BossSound.play(level, feet.add(0, KaplanEntity.HEIGHT * 0.7, 0), "entity.kaplan.vent", 5.0F, 0.8F);
        GroundTell ring = KaplanTells.all(new GroundMark(feet, VENT_IN, KaplanEntity.FX.get("ash")),
                new GroundMark(feet, VENT_OUT, KaplanEntity.FX.get("ash")));
        him.actors().tells.add(VENT_TELL, ring, () -> {
            done();
            if (!him.clampActs()) return;
            for (Player p : him.actors().players(level)) {
                double d = Math.hypot(p.getX() - feet.x, p.getZ() - feet.z);
                if (d < VENT_IN || d > VENT_OUT || Math.abs(p.getY() - feet.y) > 5.0) continue;
                p.hurt(BossDamage.blow(him, "kaplan_vent"), KaplanActors.share(VENT));
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
            }
            for (int i = 0; i < 90; i++) {
                double a = i * Math.PI * 2.0 / 90.0, r = VENT_IN + (VENT_OUT - VENT_IN) * level.getRandom().nextDouble();
                level.sendParticles(KaplanEntity.FX.get(fx), feet.x + Math.cos(a) * r, feet.y + 1.0, feet.z + Math.sin(a) * r,
                        1, 0.3, 0.6, 0.3, 0.01);
            }
            if (stands) him.actors().embers.smoke(level, feet, VENT_IN, VENT_OUT, VENT_STAND, fx);
            BossSound.play(level, feet, "entity.kaplan.vent_cough", 5.0F, 0.7F);
        });
    }

    // ---- Coal Lob ----

    private void lob(ServerLevel level) {
        int coals = thrown(Math.min(3, him.phase()));
        List<Vec3> spots = new ArrayList<>();
        List<Player> far = him.actors().farthest(level, coals);
        for (Player p : far) spots.add(new Vec3(p.getX(), p.getY(), p.getZ()));
        // More coals than players: the rest fall on the Span, well apart from the marked ones.
        spots.addAll(across(level, coals - spots.size(), LOB_RADIUS, spots));
        KaplanBody.cue(him, KaplanBody.Cue.COAL_LOB);
        Vec3 vents = him.position().add(0, KaplanEntity.HEIGHT * 0.8, 0);
        BossSound.play(level, vents, "entity.kaplan.vent_cough", 5.0F, 0.9F);
        GroundTell marks = marks(spots, LOB_RADIUS);
        him.actors().tells.add(LOB_TELL, marks, () -> {
            level.sendParticles(KaplanEntity.FX.get("coal"), vents.x, vents.y, vents.z, 12 * spots.size(), 1.0, 1.0, 1.0, 0.3);
            him.actors().tells.add(LOB_FLIGHT, marks, () -> {
                done(); // coughed and in the air: they land whatever has become of him
                for (Vec3 at : spots) {
                    land(level, at, LOB_RADIUS, LOB, "kaplan_coal", "coal");
                    for (SpanKey k : him.actors().keys(level)) {
                        if (k.position().distanceTo(at) <= LOB_KEYS) k.strike(LOB_KEY);
                    }
                    him.actors().embers.coals(level, at, LOB_RADIUS, LOB_BURN);
                }
            });
        });
    }

    // ---- Belch, Charcoal Rain ----

    /** {@code count} circles marked across the Span at once; what was thrown lands in them {@code fall} ticks after the tell. */
    private void scatter(ServerLevel level, KaplanBody.Cue cue, int tell, int fall, int count, String fx, String blow) {
        List<Vec3> spots = across(level, count, CIRCLE, List.of());
        KaplanBody.cue(him, cue);
        Vec3 vents = him.position().add(0, KaplanEntity.HEIGHT * 0.8, 0);
        BossSound.play(level, vents, "entity.kaplan.roar", 5.0F, 0.8F);
        GroundTell marks = marks(spots, CIRCLE);
        him.actors().tells.add(tell, marks, () -> {
            level.sendParticles(KaplanEntity.FX.get("lava_spark"), vents.x, vents.y + 4.0, vents.z, 120, 1.5, 6.0, 1.5, 0.4);
            BossSound.play(level, vents, "entity.kaplan.vent", 6.0F, 0.5F);
            // The rain falls over its forty ticks, a circle at a time; the Belch's cinders land together at the end.
            boolean rain = cue == KaplanBody.Cue.CHARCOAL_RAIN;
            for (int i = 0; i < spots.size(); i++) {
                Vec3 at = spots.get(i);
                int wait = rain ? Math.max(8, fall * (i + 1) / spots.size()) : fall;
                boolean last = i == spots.size() - 1;
                him.actors().tells.add(wait, new GroundMark(at, CIRCLE, KaplanEntity.FX.get("ash")), () -> {
                    if (last) done();
                    land(level, at, CIRCLE, CINDER, blow, fx);
                });
            }
            if (spots.isEmpty()) done();
        });
    }

    private GroundTell marks(List<Vec3> spots, double radius) {
        List<GroundTell> marks = new ArrayList<>();
        for (Vec3 at : spots) marks.add(new GroundMark(at, radius, KaplanEntity.FX.get("ash")));
        return KaplanTells.all(marks.toArray(GroundTell[]::new));
    }

    private void land(ServerLevel level, Vec3 at, double radius, float share, String blow, String fx) {
        for (Player p : him.actors().players(level)) {
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= radius && Math.abs(p.getY() - at.y) <= 4.0) {
                p.hurt(BossDamage.blow(him, blow), KaplanActors.share(share));
            }
        }
        level.sendParticles(KaplanEntity.FX.get(fx), at.x, at.y + 0.4, at.z, 40, radius * 0.5, 0.4, radius * 0.5, 0.15);
        BossSound.play(level, at, "entity.kaplan.slab_crumble", 2.0F, 1.2F);
    }

    /**
     * {@code count} spots on the Span's standing bays, each {@code 2 * radius} clear of every other and of {@code taken}.
     * One pier is left out of every throw (the one nearest the most players, so there is always a way out in reach),
     * and nothing is marked on the landing.
     */
    private List<Vec3> across(ServerLevel level, int count, double radius, List<Vec3> taken) {
        List<Vec3> spots = new ArrayList<>();
        if (count <= 0) return spots;
        KaplanArena arena = him.arena();
        RandomSource random = him.getRandom();
        double clearZ = clearPier(level);
        List<Vec3> all = new ArrayList<>(taken);
        for (int tries = 0; tries < count * 12 && spots.size() < count; tries++) {
            int bay = random.nextInt(KaplanArena.BAYS);
            if (!him.bays().standing(bay)) continue;
            Vec3 at = arena.onBay(bay, (random.nextDouble() * 2.0 - 1.0) * (KaplanArena.SPAN_HALF - radius),
                    (random.nextDouble() * 2.0 - 1.0) * (KaplanArena.BAY / 2.0 + 1.0));
            if (Math.abs(at.z - clearZ) < radius + KaplanArena.PIER / 2.0 + 0.5) continue; // the clear pier
            if (at.z > arena.origin().getZ() + KaplanArena.PIT_SOUTH - radius) continue; // the landing
            boolean apart = true;
            for (Vec3 other : all) {
                if (other.distanceTo(at) < radius * 2.0) apart = false;
            }
            if (!apart) continue;
            spots.add(at);
            all.add(at);
        }
        return spots;
    }

    /** The middle z of the pier this throw leaves clear: the one nearest the players' middle. */
    double clearPier(ServerLevel level) {
        KaplanArena arena = him.arena();
        List<Player> players = him.actors().players(level);
        double z = players.stream().mapToDouble(Player::getZ).average().orElse(arena.bayZ(2));
        double best = 0.0, bestD = Double.MAX_VALUE;
        for (int pier = 0; pier < KaplanArena.BAYS - 1; pier++) {
            double pz = arena.origin().getZ() + KaplanArena.bayNorth(pier) - KaplanArena.PIER / 2.0;
            if (Math.abs(pz - z) < bestD) {
                bestD = Math.abs(pz - z);
                best = pz;
            }
        }
        return best;
    }
}
