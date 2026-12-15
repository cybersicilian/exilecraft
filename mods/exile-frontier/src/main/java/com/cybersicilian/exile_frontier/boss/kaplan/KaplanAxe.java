package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossCombo;
import com.cybersicilian.exile_frontier.boss.BossCombo.Link;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Kaplan's Axe, the first of his three actors (docs/bosses/23-kaplan.md, Attacks): ember lanes, wedges and footprints
 * on the deck, each asked of the AttackDirector as the actor {@link KaplanActors#AXE}.
 * <ul>
 *   <li><b>Felling Stroke</b>: he plants, an ember lane 7 wide runs {@link #REACH} toward his target for {@link #TELL}
 *   ticks; 45% in the lane, keys in it take 40%, and the axe <b>sticks</b> {@link #STUCK} ticks and takes {@link
 *   #WRENCH} to wrench free. He can't step while it is in: the window to take a bay's last key.</li>
 *   <li><b>Swath</b>: he plants; a half-circle ahead from {@link #SWATH_IN} to {@link #SWATH_OUT} for {@link
 *   #SWATH_TELL}; 35% and knocked back along the Span, never sideways into a gap.</li>
 *   <li><b>Stamp</b>: a foot lifts; its print darkens for {@link #STAMP_TELL}; 50% under it, and everyone else standing
 *   on that bay is thrown up for 10%. Jump as it lands, or be off the bay.</li>
 *   <li><b>Double Fell</b> (phase 2): the Stroke twice, the second lane at the nearest player {@link #SECOND} ticks
 *   after the first. Only the second sticks.</li>
 *   <li><b>Bearded Hook</b> (phase 2, while the beard is whole): a 90° cone {@link #HOOK_LONG} long for {@link
 *   #HOOK_TELL}; hooks the nearest player in it to his feet for 15% and a second's Slowness, then grace. A raised
 *   shield turns it.</li>
 *   <li><b>Felling Run</b> (phase 3): he crouches and roars ({@link #RUN_TELL}) with his next three footfalls drawn
 *   down the Span and a lane between them, then runs. Footprints 50%, the lane 30% and thrown aside. A footfall on a
 *   bay with one key left tears it out: the bay drops at once and he is brought low, or falls on the third (he plants
 *   on it).</li>
 *   <li><b>Cleave</b> (phase 4): he plants; a lane down the Span's middle to its far end for {@link #CLEAVE_TELL};
 *   50%. No keys lie on it, and no Lava Spout lands within 20 ticks of it ({@link #cleaveLands}).</li>
 * </ul>
 * The moves run in <b>strings</b> that branch on the dodge ({@link BossCombo}): a Swath you duck under him is followed
 * by a Stamp, one you outrun by a Felling Stroke down your lane, and a Hook that misses by a Double Fell. A string
 * turns to a new player once it draws blood, and none follows a stuck axe: the stick is always the window. In the
 * Last Fall's stand he throws only Double Fells.
 */
final class KaplanAxe implements BossCombo.Dancer<KaplanAxe.Move, KaplanAxe.Read> {
    enum Move { STROKE, SWATH, STAMP, DOUBLE_FELL, HOOK, RUN, CLEAVE }

    /** What he reads of his partner between links: how far they stand from his feet, and his phase. */
    record Read(double dist, int phase, boolean last) {
    }

    static final int TELL = 35, STUCK = 60, WRENCH = 20, SECOND = 40;
    /** Ticks between strings, before the director has its say. */
    static final int REST = 50;
    static final double REACH = 34.0, HALF = 3.5;
    static final float STROKE = 0.45F, KEY_CUT = 0.4F;
    static final int SWATH_TELL = 30, STAMP_TELL = 25, HOOK_TELL = 25, RUN_TELL = 30, RUN_STEP = 12, CLEAVE_TELL = 40;
    static final double SWATH_IN = 9.0, SWATH_OUT = 28.0, HOOK_LONG = 12.0;
    static final float SWATH = 0.35F, STAMP = 0.50F, STAMP_BAY = 0.10F, HOOK = 0.15F, RUN_FOOT = 0.50F, RUN_LANE = 0.30F,
            CLEAVE = 0.50F;
    /** Links to a string at most. */
    private static final int STRING = 3;

    private static final List<Link<Move, Read>> LINKS = List.of(
            new Link<>(null, r -> r.phase() == 1 && !r.last(), Move.STROKE, 0, 3),
            new Link<>(null, r -> !r.last() && r.dist() <= SWATH_OUT, Move.SWATH, 0, 3),
            new Link<>(null, r -> !r.last() && r.dist() <= 12.0, Move.STAMP, 0, 2),
            new Link<>(null, r -> true, Move.DOUBLE_FELL, 0, 3),
            new Link<>(null, r -> !r.last() && r.dist() <= HOOK_LONG, Move.HOOK, 0, 2),
            new Link<>(null, r -> !r.last() && r.dist() >= 10.0, Move.RUN, 0, 2),
            new Link<>(null, r -> !r.last(), Move.CLEAVE, 0, 2),
            new Link<>(Move.SWATH, r -> r.dist() < SWATH_IN, Move.STAMP, 10, 1),
            new Link<>(Move.SWATH, r -> r.dist() > SWATH_OUT, Move.STROKE, 10, 1),
            new Link<>(Move.HOOK, r -> true, Move.DOUBLE_FELL, 10, 1));

    /** One footfall of a planned run: the foot, the bay it comes down on, and whether it is the plant that ends it. */
    private record Footfall(int foot, int bay, boolean plant) {
    }

    private final KaplanEntity him;
    private final BossCombo<Move, Read> combo;
    private int stuck;
    private int rest = REST;
    private boolean swinging;
    private final List<Footfall> run = new ArrayList<>();
    private int runAt = -1;
    private boolean runNorth;
    private double runFromZ;
    /** The game time his Cleave lands, for the gaps' spouts to keep clear of. */
    private long cleaveLands = Long.MIN_VALUE / 2;

    KaplanAxe(KaplanEntity him) {
        this.him = him;
        this.combo = new BossCombo<>(this, LINKS, him.getRandom());
    }

    /** Swinging, running, or stuck in the deck: he does not stride of his own accord. */
    boolean busy() {
        return swinging || stuck > 0 || combo.running() || runAt >= 0;
    }

    boolean stuck() {
        return stuck > 0;
    }

    long cleaveLands() {
        return cleaveLands;
    }

    void reset() {
        if (stuck > 0) him.parts().stop(KaplanBody.Cue.STUCK.clip); // his hitboxes let the axe out of the deck
        swinging = false;
        stuck = 0;
        rest = REST;
        runAt = -1;
        run.clear();
        combo.stop();
        him.director().release(KaplanActors.AXE, him.level().getGameTime());
    }

    void tick(ServerLevel level, @Nullable Player target) {
        if (stuck > 0) {
            if (--stuck == WRENCH) {
                KaplanBody.cue(him, KaplanBody.Cue.WRENCH);
                BossSound.play(level, him.feetAt(), "entity.kaplan.axe_wrench", 4.0F, 0.5F);
            }
            return;
        }
        combo.tick();
        if (busy() || target == null || --rest > 0 || him.stride().stepping()) return;
        Vec3 feet = him.feetAt();
        if (Math.hypot(target.getX() - feet.x, target.getZ() - feet.z) > REACH + 4.0 && !him.lastStand()) return; // he strides nearer first
        if (!combo.open(target, STRING)) rest = 10;
    }

    // ---- the strings (BossCombo.Dancer) ----

    @Override
    public @Nullable Read read(LivingEntity partner) {
        if (!partner.isAlive() || !him.arena().floor().contains(partner.position())) return null;
        Vec3 feet = him.feetAt();
        return new Read(Math.hypot(partner.getX() - feet.x, partner.getZ() - feet.z), him.phase(), him.lastStand());
    }

    @Override
    public boolean can(Move move) {
        int phase = him.phase();
        if (him.lastStand()) return move == Move.DOUBLE_FELL;
        return switch (move) {
            case STROKE, SWATH, STAMP -> true;
            case DOUBLE_FELL -> phase >= 2;
            case HOOK -> phase >= 2 && !him.parts().broken("axe_beard");
            case RUN -> phase >= 3;
            case CLEAVE -> phase >= 4;
        };
    }

    @Override
    public int beat(Move move) {
        return switch (move) {
            case STROKE -> KaplanStride.PLANT + TELL;
            case SWATH -> KaplanStride.PLANT + SWATH_TELL;
            case STAMP -> STAMP_TELL;
            case DOUBLE_FELL -> KaplanStride.PLANT + TELL + SECOND;
            case HOOK -> HOOK_TELL;
            case RUN -> RUN_TELL + 3 * RUN_STEP;
            case CLEAVE -> KaplanStride.PLANT + CLEAVE_TELL;
        };
    }

    @Override
    public boolean perform(Move move, LivingEntity partner) {
        if (!(partner instanceof Player target) || !(him.level() instanceof ServerLevel level) || !him.canAct()
                || swinging || stuck > 0 || him.stride().stepping()) return false;
        if (move == Move.RUN && !planRun(target)) return false;
        // A Double Fell is two landings: its second asks again as the first lands.
        int lands = move == Move.DOUBLE_FELL ? KaplanStride.PLANT + TELL : beat(move);
        if (!him.actors().admit(KaplanActors.AXE, target, lands)) {
            run.clear();
            return false;
        }
        swinging = true;
        switch (move) {
            case STROKE -> planted(level, target, () -> stroke(level, target, TELL, true, false));
            case DOUBLE_FELL -> planted(level, target, () -> stroke(level, target, TELL, false, true));
            case SWATH -> planted(level, target, () -> swath(level, target));
            case CLEAVE -> {
                cleaveLands = level.getGameTime() + KaplanStride.PLANT + CLEAVE_TELL;
                planted(level, target, () -> cleave(level, target));
            }
            case STAMP -> stamp(level, target);
            case HOOK -> hook(level, target);
            case RUN -> crouch(level);
        }
        return true;
    }

    @Override
    public void between(Move next, LivingEntity partner, int ticks) {
        // He holds where he stands: every link is thrown from his feet.
    }

    @Override
    public @Nullable LivingEntity nextPartner(Set<UUID> bled) {
        if (!(him.level() instanceof ServerLevel level)) return null;
        return him.actors().players(level).stream().filter(p -> !bled.contains(p.getUUID()))
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(him))).orElse(null);
    }

    @Override
    public void ended(boolean clean, int links) {
        rest = REST;
    }

    // ---- shared ----

    /** He plants toward {@code target}, then {@code then}. */
    private void planted(ServerLevel level, Player target, Runnable then) {
        him.stride().plant(target.getZ() > him.feetAt().z);
        KaplanBody.cue(him, KaplanBody.Cue.PLANT);
        him.windupFor(KaplanStride.PLANT, null, () -> {
            if (act()) then.run();
        });
    }

    /** Whether a blow may still go on; if he was brought low or fell while it was up, it is lost. */
    private boolean act() {
        if (him.canAct()) return true;
        swinging = false;
        return false;
    }

    private Vec3 toward(Vec3 from, Vec3 to) {
        Vec3 dir = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        return dir.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
    }

    private static float yawOf(Vec3 dir) {
        return (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private void blood(Player p, String blow, float share) {
        if (p.hurt(BossDamage.blow(him, blow), KaplanActors.share(share))) combo.drewBlood(p);
    }

    /** Whether {@code at} is in the lane from {@code from} along {@code dir}, {@code reach} long, on or a little over the deck. */
    static boolean inLane(Vec3 at, Vec3 from, Vec3 dir, double reach) {
        double dx = at.x - from.x, dz = at.z - from.z;
        double along = dx * dir.x + dz * dir.z;
        double across = Math.abs(dx * dir.z - dz * dir.x);
        return along >= -1.0 && along <= reach && across <= HALF && at.y >= from.y - 1.0 && at.y <= from.y + 4.0;
    }

    static boolean inLane(Vec3 at, Vec3 from, Vec3 dir) {
        return inLane(at, from, dir, REACH);
    }

    // ---- Felling Stroke, Double Fell ----

    /** The axe goes up and the lane is drawn toward the target where they stand now. */
    private void stroke(ServerLevel level, Player target, int tell, boolean stick, boolean again) {
        Vec3 from = him.feetAt();
        Vec3 dir = toward(from, target.position());
        KaplanBody.cue(him, KaplanBody.Cue.FELL);
        BossSound.play(level, from.add(0, KaplanEntity.HEIGHT, 0), "entity.kaplan.axe_windup", 4.0F, 0.4F);
        him.windupFor(tell, new GroundLane(from, from.add(dir.scale(REACH)), HALF, KaplanEntity.FX.get("ember")), () -> {
            if (!act()) return;
            bite(level, from, dir, stick);
            if (!again) return;
            // The second lane follows the nearest player, and only it sticks.
            Player next = (Player) nextPartner(Set.of());
            if (next == null || !him.actors().admit(KaplanActors.AXE, next, SECOND)) {
                swinging = false;
                return;
            }
            swinging = true;
            stroke(level, next, SECOND, true, false);
        });
    }

    private void bite(ServerLevel level, Vec3 from, Vec3 dir, boolean stick) {
        swinging = false;
        if (stick) {
            stuck = STUCK + WRENCH;
            KaplanBody.cue(him, KaplanBody.Cue.STUCK);
        }
        for (Player p : him.actors().players(level)) {
            if (inLane(p.position(), from, dir, REACH)) blood(p, "kaplan_felling_stroke", STROKE);
        }
        for (SpanKey k : him.actors().keys(level)) {
            if (inLane(k.position(), from, dir, REACH)) k.strike(KEY_CUT);
        }
        for (double d = 2.0; d <= REACH; d += 3.0) {
            Vec3 at = from.add(dir.scale(d));
            level.sendParticles(KaplanEntity.FX.get("char_flake"), at.x, at.y + 0.2, at.z, 4, HALF / 2, 0.1, 0.6, 0.08);
        }
        Vec3 at = from.add(dir.scale(REACH / 2));
        BossSound.play(level, at, "entity.kaplan.axe_bite", 5.0F, 0.5F);
        BossSound.play(level, at, "entity.kaplan.cleave", 2.0F, 0.7F);
    }

    // ---- Swath ----

    private void swath(ServerLevel level, Player target) {
        Vec3 feet = him.feetAt();
        GroundArc arc = new GroundArc(feet, yawOf(toward(feet, target.position())), SWATH_IN, SWATH_OUT, 90.0,
                KaplanEntity.FX.get("ember"));
        KaplanBody.cue(him, KaplanBody.Cue.SWATH);
        BossSound.play(level, feet.add(0, 12, 0), "entity.kaplan.axe_windup", 4.0F, 0.6F);
        him.windupFor(SWATH_TELL, arc, () -> {
            if (!act()) return;
            swinging = false;
            for (Player p : him.actors().players(level)) {
                if (!arc.contains(p.position()) || p.getY() < feet.y - 1.0 || p.getY() > feet.y + 4.0) continue;
                blood(p, "kaplan_swath", SWATH);
                // Back along the Span, never sideways into a gap.
                p.setDeltaMovement(0.0, 0.4, p.getZ() >= feet.z ? 1.6 : -1.6);
                p.hurtMarked = true;
            }
            BossSound.play(level, feet, "entity.kaplan.cleave", 4.0F, 0.9F);
        });
    }

    // ---- Stamp ----

    private void stamp(ServerLevel level, Player target) {
        KaplanArena arena = him.arena();
        int foot = target.getX() < arena.x() ? 0 : 1;
        int bay = foot == 0 ? him.stride().left() : him.stride().right();
        Vec3 at = new Vec3(arena.x() + (foot == 0 ? -KaplanStride.FOOT_X : KaplanStride.FOOT_X), arena.walkY(),
                him.stride().footZ(foot));
        KaplanBody.cue(him, KaplanBody.Cue.STAMP);
        BossSound.play(level, at, "entity.kaplan.bay_creak", 3.0F, 0.8F);
        GroundTell print = KaplanTells.rect(at, KaplanEmbers.FOOT_HALF_X, KaplanEmbers.FOOT_HALF_Z, KaplanEntity.FX.get("ember"));
        GroundTell dust = (lvl, progress) -> lvl.sendParticles(KaplanEntity.FX.get("sawdust"), arena.x(), arena.walkY() - 1.5,
                arena.bayZ(bay), 10, KaplanArena.SPAN_HALF / 2.0, 0.1, KaplanArena.BAY / 2.0, 0.01);
        him.windupFor(STAMP_TELL, KaplanTells.all(print, dust), () -> {
            if (!act()) return;
            swinging = false;
            for (Player p : him.actors().players(level)) {
                boolean under = Math.abs(p.getX() - at.x) <= KaplanEmbers.FOOT_HALF_X
                        && Math.abs(p.getZ() - at.z) <= KaplanEmbers.FOOT_HALF_Z && p.getY() <= at.y + 4.0 && p.getY() >= at.y - 1.0;
                if (under) {
                    blood(p, "kaplan_stamp", STAMP);
                } else if (arena.bayAt(p.getZ()) == bay && p.onGround() && Math.abs(p.getY() - arena.walkY()) < 1.5) {
                    blood(p, "kaplan_stamp", STAMP_BAY); // the whole bay jumps: thrown up two blocks
                    p.setDeltaMovement(p.getDeltaMovement().x, 0.75, p.getDeltaMovement().z);
                    p.hurtMarked = true;
                }
            }
            level.sendParticles(KaplanEntity.FX.get("sawdust"), at.x, at.y + 0.3, at.z, 60, 2.5, 0.2, 3.0, 0.1);
            BossSound.play(level, at, "entity.kaplan.stride", 5.0F, 0.3F);
        });
    }

    // ---- Bearded Hook ----

    private void hook(ServerLevel level, Player target) {
        Vec3 feet = him.feetAt();
        Vec3 dir = toward(feet, target.position());
        GroundArc cone = new GroundArc(feet, yawOf(dir), 0.5, HOOK_LONG, 45.0, KaplanEntity.FX.get("ember"));
        KaplanBody.cue(him, KaplanBody.Cue.HOOK);
        BossSound.play(level, feet.add(0, 8, 0), "entity.kaplan.grip", 4.0F, 0.6F);
        him.windupFor(HOOK_TELL, cone, () -> {
            if (!act()) return;
            swinging = false;
            if (him.parts().broken("axe_beard")) return; // broken while it was up: nothing to hook with
            Player caught = him.actors().players(level).stream()
                    .filter(p -> cone.contains(p.position()) && p.getY() >= feet.y - 1.0 && p.getY() <= feet.y + 4.0)
                    .min(Comparator.comparingDouble(p -> p.distanceToSqr(feet))).orElse(null);
            if (caught == null) return;
            if (caught.isBlocking()) { // taken on a shield
                BossSound.play(level, caught.position(), "entity.kaplan.clank", 2.0F, 0.8F);
                return;
            }
            blood(caught, "kaplan_hook", HOOK);
            Vec3 to = feet.add(dir.scale(2.0));
            caught.teleportTo(to.x, to.y + 0.1, to.z);
            caught.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2));
            him.director().grace(caught.getUUID(), level.getGameTime());
            BossSound.play(level, to, "entity.kaplan.axe_bite", 3.0F, 1.1F);
        });
    }

    // ---- Felling Run ----

    /** Plans up to three footfalls toward {@code target}: two strides and the plant. False when there is no room to run. */
    private boolean planRun(Player target) {
        run.clear();
        KaplanStride stride = him.stride();
        SpanBays bays = him.bays();
        int[] feet = {stride.left(), stride.right()};
        runNorth = him.arena().nearestBay(target.getZ()) > Math.max(feet[0], feet[1])
                || (him.arena().nearestBay(target.getZ()) >= Math.min(feet[0], feet[1]) && target.getZ() < him.feetAt().z);
        for (int i = 0; i < 2; i++) {
            int lo = Math.min(feet[0], feet[1]), hi = Math.max(feet[0], feet[1]);
            int to = runNorth ? hi + 1 : lo - 1;
            if (!bays.standing(to)) break;
            int foot = feet[0] == feet[1] ? 0 : (runNorth ? (feet[0] == lo ? 0 : 1) : (feet[0] == hi ? 0 : 1));
            feet[foot] = to;
            run.add(new Footfall(foot, to, false));
        }
        if (run.isEmpty()) return false;
        if (feet[0] != feet[1]) {
            int front = runNorth ? Math.max(feet[0], feet[1]) : Math.min(feet[0], feet[1]);
            run.add(new Footfall(feet[0] == front ? 1 : 0, front, true));
        }
        return true;
    }

    private Vec3 printAt(Footfall f) {
        KaplanArena arena = him.arena();
        return new Vec3(arena.x() + (f.foot() == 0 ? -KaplanStride.FOOT_X : KaplanStride.FOOT_X), arena.walkY(), arena.bayZ(f.bay()));
    }

    /** The crouch and roar: every footfall to come is drawn, and the lane between them. */
    private void crouch(ServerLevel level) {
        Vec3 from = him.feetAt();
        runFromZ = from.z;
        List<GroundTell> marks = new ArrayList<>();
        for (Footfall f : run) {
            marks.add(KaplanTells.rect(printAt(f), KaplanEmbers.FOOT_HALF_X, KaplanEmbers.FOOT_HALF_Z, KaplanEntity.FX.get("ember")));
        }
        Vec3 end = new Vec3(from.x, from.y, him.arena().bayZ(run.getLast().bay()));
        marks.add(new GroundLane(from, end, HALF, KaplanEntity.FX.get("ember")));
        GroundTell all = KaplanTells.all(marks.toArray(GroundTell[]::new));
        KaplanBody.cue(him, KaplanBody.Cue.FELLING_RUN);
        BossSound.play(level, from.add(0, KaplanEntity.HEIGHT * 0.7, 0), "entity.kaplan.roar", 6.0F, 0.5F);
        him.windupFor(RUN_TELL, all, () -> {
            if (!act()) return;
            him.actors().tells.add(run.size() * RUN_STEP, all, () -> { }); // the prints stay drawn until he has run them
            runAt = 0;
            step(level);
        });
    }

    private void step(ServerLevel level) {
        Footfall f = run.get(runAt);
        boolean off = f.plant() ? him.stride().plant(!runNorth, RUN_STEP) : him.stride().step(him.bays(), runNorth, RUN_STEP);
        if (!off) endRun();
    }

    private void endRun() {
        runAt = -1;
        run.clear();
        swinging = false;
        rest = REST;
    }

    /** One of his feet came down (the entity tells every footfall): a run's footfall lands here. */
    void footfall(ServerLevel level, int foot) {
        if (runAt < 0 || runAt >= run.size()) return;
        Footfall f = run.get(runAt);
        KaplanArena arena = him.arena();
        Vec3 at = new Vec3(arena.x() + (foot == 0 ? -KaplanStride.FOOT_X : KaplanStride.FOOT_X), arena.walkY(),
                him.stride().footZ(foot));
        double lo = Math.min(runFromZ, at.z) - 1.0, hi = Math.max(runFromZ, at.z) + 1.0;
        for (Player p : him.actors().players(level)) {
            if (p.getY() < at.y - 1.0 || p.getY() > at.y + 4.0) continue;
            if (Math.abs(p.getX() - at.x) <= KaplanEmbers.FOOT_HALF_X && Math.abs(p.getZ() - at.z) <= KaplanEmbers.FOOT_HALF_Z) {
                blood(p, "kaplan_felling_run", RUN_FOOT);
            } else if (Math.abs(p.getX() - arena.x()) <= HALF && p.getZ() >= lo && p.getZ() <= hi) {
                blood(p, "kaplan_felling_run", RUN_LANE);
                p.setDeltaMovement(p.getX() >= arena.x() ? 1.1 : -1.1, 0.4, 0.0); // thrown aside, onto the deck
                p.hurtMarked = true;
            }
        }
        runFromZ = at.z;
        runAt++;
        boolean last = runAt >= run.size();
        // A bay with one key left: his footfall tears it out, and the bay drops at once under that foot.
        if (him.bays().state(f.bay()) == SpanBays.Bay.STANDING && him.bays().keys(f.bay()) == 1) {
            endRun();
            him.bays().fall(level, f.bay());
            return;
        }
        if (last) {
            endRun();
        } else {
            step(level);
        }
    }

    // ---- Cleave ----

    private void cleave(ServerLevel level, Player target) {
        KaplanArena arena = him.arena();
        Vec3 from = him.feetAt();
        boolean south = target.getZ() > from.z;
        double endZ = arena.origin().getZ() + (south ? KaplanArena.PIT_SOUTH + 1.0 : KaplanArena.bayNorth(KaplanArena.KINGS_BAY));
        Vec3 dir = new Vec3(0.0, 0.0, south ? 1.0 : -1.0);
        double reach = Math.abs(endZ - from.z);
        KaplanBody.cue(him, KaplanBody.Cue.CLEAVE);
        BossSound.play(level, from.add(0, KaplanEntity.HEIGHT, 0), "entity.kaplan.axe_windup", 5.0F, 0.3F);
        him.windupFor(CLEAVE_TELL, new GroundLane(from, new Vec3(from.x, from.y, endZ), HALF, KaplanEntity.FX.get("ember")), () -> {
            if (!act()) return;
            swinging = false;
            for (Player p : him.actors().players(level)) {
                if (inLane(p.position(), from, dir, reach)) blood(p, "kaplan_cleave", CLEAVE);
            }
            for (double d = 2.0; d <= reach; d += 2.0) {
                level.sendParticles(KaplanEntity.FX.get("sawdust"), from.x, from.y + 0.2, from.z + dir.z * d, 6, 0.4, 0.1, 0.8, 0.1);
            }
            BossSound.play(level, from.add(dir.scale(reach / 2)), "entity.kaplan.cleave", 6.0F, 0.5F);
        });
    }
}
