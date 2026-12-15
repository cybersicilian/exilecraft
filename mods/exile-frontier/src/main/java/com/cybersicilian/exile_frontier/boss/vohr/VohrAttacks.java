package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import com.cybersicilian.exile_frontier.boss.vohr.VohrShadow.Lane;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.Act;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Vohr Ym Terat's attacks (docs/bosses/24-vohr-ym-terat.md § Attacks), each a fair blow through
 * {@code FrontierBoss.windup}: its tell is its clip, marked on the floor, and it lands on the clip's impact frame
 * (tools/textures/boss_drafts/vohr_ym_terat_clips.py keeps the same numbers). Every one asks the shared
 * {@code AttackDirector} first. She dances them in strings ({@link VohrCombos}): each blow lands, she reads where her
 * partner went, and the next is the one that answers it; between strings she rests {@link #REST} ticks. Damage is her
 * attack damage times the blow's weight: the reap is the unit (a share of an on-band player's health, the plan's 30%).
 *
 * <ul>
 *   <li><b>Shadow Reap</b>: she turns her back to the key light and stretches tall; her shadow darkens; its line is set
 *   {@link #REAP_LOCK} ticks before the scythe comes down along it. Everyone in it is reaped and she heals
 *   {@link #FARE} of her health a head (fare taken); a reap that takes no one leaves her <b>Unpaid</b>. In the second
 *   act it is the <b>Twin Reap</b>: the two brightest lights each cast a shadow, Unpaid only if both come down empty.
 *   In the Dissonant encore her shadow <b>walks</b>: a lane that took someone stays on the floor {@link #WALK_TICKS}
 *   ticks, cutting whoever stands in it each second. In Hollow, once she has been Unpaid, each reap's tell begins by
 *   snuffing the key light ({@link VohrShadow#snuffKey}).</li>
 *   <li><b>Scythe Sweep</b>: a 200° arc ahead, {@link #SWEEP_INNER} to {@link #SWEEP_OUTER} blocks (the bare haft's
 *   {@link #HAFT_OUTER} once the blade is broken); in the second act a return pass follows.</li>
 *   <li><b>The Turning</b>: her head turns to whoever stands behind her, and the scythe hooks a 140° arc there.</li>
 *   <li><b>Long Step</b>: a ring at her partner's feet; she covers up to {@link #STEP_REACH} blocks in one stride and
 *   lands on it.</li>
 *   <li><b>Pierce</b> (second act, the spike whole): she draws the spike up out of her shadow and throws it down a marked
 *   lane to her partner, {@link #PIERCE_REACH} blocks out and back; it hits everyone on the lane on each pass.</li>
 *   <li>The links only a string dances: the <b>backhand</b> back through the sweep's arc, and in the second act the
 *   <b>held sweep</b> (her arabesque: wound still too long), the <b>pirouette</b> (a ring all round her), the
 *   <b>fouettés</b> (three whipped turns, the ring cut on each, {@link #FOUETTE_PASSES}) and the <b>feint</b> (her
 *   port de bras: a sweep's wind with no mark, landing nothing). A string read clean ends in her <b>bow</b>, her
 *   révérence ({@link #bow}).</li>
 *   <li><b>The Great Reap</b> (lights out): everyone within {@link #GREAT_RADIUS} blocks who holds no light and
 *   stands in none.</li>
 * </ul>
 */
final class VohrAttacks {
    /** Ticks she rests after a string before the next opens. */
    static final int REST = 24;
    static final int REAP_TELL = 30, REAP_LOCK = 10, SWEEP_TELL = 18, SWEEP2_TELL = 16, SWEEP2_RETURN = 28,
            TURN_TELL = 20, STEP_TELL = 24, STEP_MOVE = 18, PIERCE_TELL = 26, PIERCE_BACK = 52;
    /** The links' tells (their clips' impact frames); the feint's beat, when she snaps out of it; the bow's length. */
    static final int BACKHAND_TELL = 12, HELD_TELL = 26, PIROUETTE_TELL = 15, FEINT_BEAT = 14, BOW_TICKS = 36;
    /**
     * The fouettés' three turns, each cutting the ring round her, by the clip's impact frames: two counts apart, so
     * whoever is caught in the first has the next two to get out. A player is cut once by the three.
     */
    static final int[] FOUETTE_PASSES = {15, 28, 41};
    /** Weights of her attack damage: the reap is the unit. */
    static final float REAP = 1.0F, SWEEP = 0.83F, TURN = 0.83F, STEP = 0.67F, PIERCE = 0.73F, PIROUETTE = 0.77F,
            GREAT = 1.5F;
    /** The encore's walking shadow: how long a lane stays, how often it cuts, and its weight (about 10% a second). */
    static final int WALK_TICKS = 100, WALK_EVERY = 20;
    static final float WALK = 0.33F;
    /** The share of her health she heals for each player a reap takes. */
    static final float FARE = 0.02F;
    static final double SWEEP_INNER = 2.0, SWEEP_OUTER = 5.5, HAFT_OUTER = 3.5, SWEEP_HALF = 100.0;
    static final double TURN_INNER = 1.5, TURN_OUTER = 5.0, TURN_HALF = 70.0, PIROUETTE_OUTER = 5.0;
    static final double STEP_REACH = 12.0, STEP_RING = 2.0, PIERCE_REACH = 16.0, PIERCE_HALF = 1.0, GREAT_RADIUS = 12.0;
    private static final ParticleOptions TELL = new DustParticleOptions(new Vector3f(0.95F, 0.95F, 1.0F), 1.4F);
    static final ParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.8F, 0.3F), 1.4F);

    private final VohrYmTeratEntity her;
    private final VohrCombos combos;
    private int cooldown = 60;
    /** On her knees, whether this turn is the kneel strike's (she alternates it with her dance). */
    private boolean kneelNext;
    /** The spike in flight: where it left, its run, and the tick it left; who it has hit on each pass. */
    private @Nullable Vec3 spikeFrom, spikeRun;
    private int spikeFor;
    private final Set<UUID> spikeHit = new HashSet<>();
    /** Its body in the air ({@code vohr_spike}, #2065), carried along the run by {@link #flySpike}. */
    private @Nullable VohrSpike spike;
    /** A reap winding up, its line not yet set: how many shadows it reaps along, and whose it aims at in the dark. */
    private int reapTelling, reapLanes;
    private @Nullable LivingEntity reapAim;
    /** The encore: lanes her shadow left on the floor, and the game time each fades. */
    private final List<Lane> walking = new ArrayList<>();
    private final List<Long> walkingUntil = new ArrayList<>();

    VohrAttacks(VohrYmTeratEntity her) {
        this.her = her;
        this.combos = new VohrCombos(her, this);
    }

    VohrCombos combos() {
        return combos;
    }

    /**
     * Server, every tick after her blows have landed: flies the spike and draws a live reap's shadows; dances the string
     * on, or opens the next when she has rested.
     */
    void tick(ServerLevel level) {
        flySpike(level);
        walk(level);
        if (reapTelling > 0) {
            reapTelling--;
            if (reapTelling % 3 == 0) VohrShadow.draw(level, her.shadow().lanes(level, reapLanes, reapAim), VohrShadow.TELL, 0.7);
        }
        if (combos.running()) {
            combos.tick();
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = her.getTarget();
        if (target == null || !target.isAlive() || her.busy()) return;
        // Fallen on the haft (Gait, #2736): no dance is left, only the sweep along the floor at whoever lies before her.
        if (her.gait().prone()) {
            if (her.sweepFromFloor(target)) cooldown = Gait.STRIKE_TELL + 10;
            return;
        }
        // On her knees, she chops at whoever is in reach every other turn, and dances what she still can between.
        kneelNext = !kneelNext;
        if (kneelNext && Kneel.kneeling(her) && VohrBody.KNEEL_STRIKE.reaches(her, target)
                && kneelStrike(target, level.getGameTime())) {
            cooldown = Kneel.TELL + 10;
            return;
        }
        if (!combos.open(target)) cooldown = 10;
    }

    /**
     * On her knees (Kneel, #2093): the scythe up over her head and chopped into the floor before her
     * {@link Kneel#TELL} ticks later, through the ring marked there.
     */
    private boolean kneelStrike(LivingEntity target, long now) {
        if (!her.director().admit(target.getUUID(), now, Kneel.TELL)) return false;
        Kneel.face(her, target);
        Vec3 at = VohrBody.KNEEL_STRIKE.at(her);
        her.act(Act.KNEEL_STRIKE);
        her.windUp(Kneel.TELL, new GroundMark(at, VohrBody.KNEEL_STRIKE.radius(), GOLD),
                () -> Kneel.lands(her, VohrBody.KNEEL_STRIKE, at, VohrShadow.FX.get("ink")));
        return true;
    }

    /** Starts {@code move} aimed at {@code partner}, as a string's link. False when the director refuses it. */
    boolean perform(VohrCombos.Move move, LivingEntity partner) {
        if (!(her.level() instanceof ServerLevel level)) return false;
        long now = level.getGameTime();
        return switch (move) {
            case SWEEP -> sweep(partner, now, returnPass());
            case SWEEP_BACK -> cut(partner, now, Act.SWEEP_BACK, BACKHAND_TELL, SWEEP_INNER, sweepOuter(), SWEEP_HALF, SWEEP);
            case SWEEP_HELD -> cut(partner, now, Act.SWEEP_HELD, HELD_TELL, SWEEP_INNER, sweepOuter(), SWEEP_HALF, SWEEP);
            case PIROUETTE -> cut(partner, now, Act.PIROUETTE, PIROUETTE_TELL, SWEEP_INNER,
                    Math.min(sweepOuter(), PIROUETTE_OUTER), 180.0, PIROUETTE);
            case FOUETTE -> fouette(partner, now);
            case TURNING -> turning(partner, now);
            case LONG_STEP -> longStep(level, partner, now);
            case PIERCE -> pierce(level, partner, now);
            case FEINT -> feint(partner);
            case REAP -> reap(level, partner, now, her.phase() >= 2);
        };
    }

    /** Ticks from {@code move}'s start to the read of the dodge: its blow, its last blow, or the spike back in hand. */
    int beat(VohrCombos.Move move) {
        return switch (move) {
            case SWEEP -> returnPass() ? SWEEP2_RETURN : SWEEP_TELL;
            case SWEEP_BACK -> BACKHAND_TELL;
            case SWEEP_HELD -> HELD_TELL;
            case PIROUETTE -> PIROUETTE_TELL;
            case FOUETTE -> FOUETTE_PASSES[FOUETTE_PASSES.length - 1];
            case TURNING -> TURN_TELL;
            case LONG_STEP -> STEP_TELL;
            case PIERCE -> PIERCE_BACK;
            case FEINT -> FEINT_BEAT;
            case REAP -> REAP_TELL;
        };
    }

    /** The second act's sweep keeps its fixed return pass until her backhand clip is baked to answer it instead. */
    private boolean returnPass() {
        return her.phase() >= 2 && !combos.baked(Act.SWEEP_BACK);
    }

    /** A string is over: she bows if it was read clean, then rests. */
    void danced(boolean bow) {
        if (bow) bow();
        cooldown = REST;
    }

    /** Her string is cut off (Unpaid, lights out): no bow, and a rest before the next. */
    void cut() {
        combos.stop();
        cooldown = REST;
    }

    private float damage(float weight) {
        return (float) her.getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

    private List<Player> players(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(Player.class, her.getBoundingBox().inflate(radius, 4.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow of {@code weight} on {@code victim}, as the named blow {@code blow} (its damage type, #1483). */
    private void strike(LivingEntity victim, float weight, String blow) {
        if (victim.hurt(BossDamage.blow(her, blow), damage(weight))) combos.drewBlood(victim);
    }

    // ---- the Shadow Reap and the Twin Reap ----

    private boolean reap(ServerLevel level, LivingEntity target, long now, boolean twin) {
        if (!her.director().admit(null, now, REAP_TELL)) return false;
        if (her.learnsLight()) her.shadow().snuffKey(level); // Hollow: she has learned the group's light
        int lanes = twin ? 2 : 1;
        her.face(her.shadow().lanes(level, lanes, target).get(0).to()); // her back to the light, down her shadow
        her.act(Act.REAP);
        reapTelling = REAP_TELL - REAP_LOCK;
        reapLanes = lanes;
        reapAim = target;
        her.windUp(REAP_TELL - REAP_LOCK, null, () -> {
            List<Lane> set = her.shadow().lanes(level, lanes, target);
            for (int i = 1; i < set.size(); i++) her.windUp(REAP_LOCK, set.get(i).tell(), () -> {});
            her.windUp(REAP_LOCK, set.get(0).tell(), () -> reaped(level, set));
        });
        return true;
    }

    private void reaped(ServerLevel level, List<Lane> lanes) {
        int taken = 0;
        Set<Lane> took = new HashSet<>();
        for (Player p : players(level, VohrShadow.LENGTH + 2)) {
            List<Lane> in = lanes.stream().filter(l -> l.contains(p.position())).toList();
            if (!in.isEmpty()) {
                strike(p, REAP, "vohr_ym_terat_reap");
                took.addAll(in);
                taken++;
            }
        }
        if (her.phase() >= 3) { // the encore: a lane that took someone stays, walking
            for (Lane lane : took) {
                walking.add(lane);
                walkingUntil.add(level.getGameTime() + WALK_TICKS);
            }
        }
        for (Lane lane : lanes) VohrShadow.draw(level, List.of(lane), VohrShadow.FX.get("reap"), 1.5);
        if (taken > 0) {
            her.heal(her.getMaxHealth() * FARE * taken);
            BossSound.play(level, her.position(), "entity.vohr_ym_terat.fare", 2.0F, 1.8F);
            com.cybersicilian.exile_frontier.boss.passive.PassiveRows.applause(her, level); // the seats of the dead (#2717)
        } else {
            her.unpaid();
        }
    }

    /** The encore's walking lanes: drawn in ink, cutting whoever stands in one each second, until they fade. */
    private void walk(ServerLevel level) {
        if (walking.isEmpty()) return;
        long now = level.getGameTime();
        for (int i = walking.size() - 1; i >= 0; i--) {
            if (now >= walkingUntil.get(i)) {
                walking.remove(i);
                walkingUntil.remove(i);
            }
        }
        if (now % 5 == 0) VohrShadow.draw(level, walking, VohrShadow.FX.get("ink"), 1.0);
        if (now % WALK_EVERY != 0) return;
        for (Player p : players(level, VohrShadow.LENGTH + 2)) {
            if (walking.stream().anyMatch(l -> l.contains(p.position()))) {
                p.hurt(BossDamage.blow(her, "vohr_ym_terat_shadow"), damage(WALK)); // a hazard, not a link: the string never counts it
            }
        }
    }

    // ---- the Scythe Sweep, the Turning, and the cuts only a string dances ----

    private double sweepOuter() {
        return her.parts().broken("blade") ? HAFT_OUTER : SWEEP_OUTER;
    }

    /**
     * A cut through an arc round her, centred on her partner (a {@code half} of 180 is the whole ring): asked of the
     * director, marked on the floor, landing on the clip's impact frame {@code tell} ticks on.
     */
    private boolean cut(LivingEntity target, long now, Act act, int tell, double inner, double outer, double half,
            float weight) {
        if (!her.director().admit(target.getUUID(), now, tell)) return false;
        her.face(target.position());
        GroundArc arc = new GroundArc(her.position(), her.getYRot(), inner, outer, half, TELL);
        her.act(act);
        her.windUp(tell, arc, () -> swept(arc, weight));
        return true;
    }

    /**
     * The fouettés: three whipped turns on the spot, the ring round her marked for all three and cut on each, every
     * player at most once. Asked of the director for the first; each turn's countdown runs on from the last.
     */
    private boolean fouette(LivingEntity target, long now) {
        if (!her.director().admit(target.getUUID(), now, FOUETTE_PASSES[0])) return false;
        her.face(target.position());
        GroundArc ring = new GroundArc(her.position(), her.getYRot(), SWEEP_INNER,
                Math.min(sweepOuter(), PIROUETTE_OUTER), 180.0, TELL);
        her.act(Act.FOUETTE);
        turns(ring, new HashSet<>(), 0);
        return true;
    }

    private void turns(GroundArc ring, Set<UUID> cut, int i) {
        int wait = i == 0 ? FOUETTE_PASSES[0] : FOUETTE_PASSES[i] - FOUETTE_PASSES[i - 1];
        her.windUp(wait, ring, () -> {
            swept(ring, PIROUETTE, cut);
            if (i + 1 < FOUETTE_PASSES.length) turns(ring, cut, i + 1);
        });
    }

    /** The feint: the sweep's wind with no mark on the floor, and nothing lands. She holds it to her beat. */
    private boolean feint(LivingEntity target) {
        her.face(target.position());
        her.act(Act.FEINT);
        her.windUp(FEINT_BEAT, null, () -> {});
        return true;
    }

    /**
     * The bow, after a string the group read clean: she folds over until her mask, her weak spot, hangs at sword height
     * for {@link #BOW_TICKS}, starting nothing.
     */
    private void bow() {
        her.act(Act.BOW);
        her.windUp(BOW_TICKS, null, () -> {});
    }

    private boolean sweep(LivingEntity target, long now, boolean twice) {
        int tell = twice ? SWEEP2_TELL : SWEEP_TELL;
        if (!her.director().admit(target.getUUID(), now, tell)) return false;
        her.face(target.position());
        GroundArc arc = new GroundArc(her.position(), her.getYRot(), SWEEP_INNER, sweepOuter(), SWEEP_HALF, TELL);
        her.act(twice ? Act.SWEEP2 : Act.SWEEP);
        her.windUp(tell, arc, () -> swept(arc, SWEEP));
        if (twice) her.windUp(SWEEP2_RETURN, arc, () -> swept(arc, SWEEP));
        return true;
    }

    private boolean turning(LivingEntity target, long now) {
        if (!her.director().admit(target.getUUID(), now, TURN_TELL)) return false;
        GroundArc arc = new GroundArc(her.position(), her.getYRot() + 180.0F, TURN_INNER, TURN_OUTER, TURN_HALF, TELL);
        her.act(Act.TURNING);
        her.windUp(TURN_TELL, arc, () -> swept(arc, TURN));
        return true;
    }

    private void swept(GroundArc arc, float weight) {
        swept(arc, weight, null);
    }

    /** Everyone in {@code arc} is cut; with {@code once}, only those it doesn't hold yet (it takes them in). */
    private void swept(GroundArc arc, float weight, @Nullable Set<UUID> once) {
        if (!(her.level() instanceof ServerLevel level)) return;
        for (Player p : players(level, arc.outer() + 1)) {
            if (arc.contains(p.position()) && Math.abs(p.getY() - her.getY()) < 4.0
                    && (once == null || once.add(p.getUUID()))) strike(p, weight, "vohr_ym_terat_scythe");
        }
    }

    // ---- the Long Step ----

    /** She steps after her partner: a ring at their feet, or {@link #STEP_REACH} blocks toward them. */
    private boolean longStep(ServerLevel level, LivingEntity partner, long now) {
        if (!her.director().admit(partner.getUUID(), now, STEP_TELL)) return false;
        Vec3 from = her.position();
        Vec3 run = partner.position().subtract(from);
        Vec3 land = run.horizontalDistance() > STEP_REACH
                ? from.add(new Vec3(run.x, 0, run.z).normalize().scale(STEP_REACH)).add(0, run.y, 0) : partner.position();
        her.face(land);
        her.act(Act.LONG_STEP);
        her.windUp(STEP_MOVE, null, () -> her.stride(land, STEP_TELL - STEP_MOVE));
        her.windUp(STEP_TELL, new GroundMark(land, STEP_RING, TELL), () -> {
            for (Player p : players(level, STEP_REACH + 6)) {
                if (p.position().distanceToSqr(land) <= STEP_RING * STEP_RING + 0.25) strike(p, STEP, "vohr_ym_terat_step");
            }
            level.sendParticles(VohrShadow.FX.get("pall"), land.x, land.y + 0.1, land.z, 30, 1.2, 0.05, 1.2, 0.04);
        });
        return true;
    }

    // ---- Pierce ----

    /** The spike thrown down a lane to her partner, who backed away from her. */
    private boolean pierce(ServerLevel level, LivingEntity aim, long now) {
        if (!her.director().admit(aim.getUUID(), now, PIERCE_TELL)) return false;
        her.face(aim.position());
        Vec3 from = her.position();
        Vec3 flat = new Vec3(aim.getX() - from.x, 0, aim.getZ() - from.z);
        if (flat.lengthSqr() < 1.0E-4) return false;
        Vec3 dir = flat.normalize();
        double reach = clear(level, from.add(0, 2.0, 0), dir);
        Vec3 to = from.add(dir.scale(reach));
        her.act(Act.PIERCE);
        her.windUp(PIERCE_TELL, new GroundLane(from, to, PIERCE_HALF, GOLD), () -> {
            if (!VohrBody.canPierce(her)) return;
            spikeFrom = from.add(0, 2.0, 0);
            spikeRun = to.subtract(from);
            spikeFor = 0;
            spikeHit.clear();
        });
        her.windUp(PIERCE_BACK, null, () -> {});  // she stands, empty-handed, until it is back
        return true;
    }

    /** How far the spike flies along {@code dir} before a wall stops it, at most {@link #PIERCE_REACH}. */
    private double clear(ServerLevel level, Vec3 start, Vec3 dir) {
        Vec3 end = start.add(dir.scale(PIERCE_REACH));
        HitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, her));
        return hit.getType() == HitResult.Type.MISS ? PIERCE_REACH : Math.max(1.0, hit.getLocation().distanceTo(start) - 0.5);
    }

    private void flySpike(ServerLevel level) {
        if (spikeFrom == null || spikeRun == null) return;
        int half = (PIERCE_BACK - PIERCE_TELL) / 2;
        if (spikeFor == half) spikeHit.clear(); // the return pass hits afresh
        double t = spikeFor < half ? (double) spikeFor / half : (double) (2 * half - spikeFor) / half;
        Vec3 at = spikeFrom.add(spikeRun.scale(Mth.clamp(t, 0.0, 1.0)));
        if (spike == null || spike.isRemoved()) spike = VohrSpike.throwFrom(level, her, at, spikeRun);
        else spike.carry(at);
        level.sendParticles(GOLD, at.x, at.y, at.z, 1, 0.08, 0.08, 0.08, 0.0); // a trail behind it
        level.sendParticles(VohrShadow.FX.get("glint"), at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        for (Player p : players(level, PIERCE_REACH + 2)) {
            Vec3 c = p.position().add(0, p.getBbHeight() / 2, 0);
            if (c.distanceToSqr(at) < 1.6 * 1.6 && spikeHit.add(p.getUUID())) strike(p, PIERCE, "vohr_ym_terat_spike");
        }
        if (++spikeFor > 2 * half) {
            spikeFrom = null;
            dropSpike(); // home in her hand
        }
    }

    private void dropSpike() {
        if (spike != null) spike.discard();
        spike = null;
    }

    // ---- lights out and the Great Reap ----

    /** The Great Reap: everyone near who holds no light and stands in none. */
    void greatReap(ServerLevel level) {
        for (Player p : players(level, GREAT_RADIUS)) {
            if (p.distanceToSqr(her) <= GREAT_RADIUS * GREAT_RADIUS && !VohrShadow.lit(level, p)) {
                strike(p, GREAT, "vohr_ym_terat_great_reap");
            }
        }
        level.sendParticles(VohrShadow.FX.get("reap"), her.getX(), her.getY() + 2.0, her.getZ(), 24, 5.0, 0.4, 5.0, 0.0);
    }

    /** Nothing of hers in flight: the spike comes home if she is cut off mid-throw, and her string ends. */
    void clear() {
        spikeFrom = null;
        dropSpike();
        walking.clear();
        walkingUntil.clear();
        reapTelling = 0;
        reapAim = null;
        combos.stop();
    }
}
