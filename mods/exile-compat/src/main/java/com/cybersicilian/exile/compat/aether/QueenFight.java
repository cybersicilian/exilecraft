package com.cybersicilian.exile.compat.aether;

import com.cybersicilian.exile.rules.boss.ChallengeOrder;
import com.cybersicilian.exile.rules.combat.ParryWindow.Outcome;
import com.cybersicilian.exile_core.combat.ParryWindow;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Valkyrie Queen reworked (#731; {@code docs/bosses/aether-side-bosses.md} § The Valkyrie Queen): she duels by
 * the old rule, a blow met and not run from. Her signature verb is the parry: raise a guard on the flash of her lance
 * and she is thrown off balance; step off the lane and you only survive.
 *
 * <ul>
 *   <li><b>Who she fights.</b> One player at a time, in turn round the group ({@link ChallengeOrder}), never by damage.
 *       The challenged player wears a silver ring over the head for her next three lunges; the next in turn a faint
 *       one. Her own target goals (most damage, hurt-by, nearest) are taken out.</li>
 *   <li><b>Lunge</b> (every 60-80 ticks; 60 below half): 25 ticks of tell on a 1.5-wide lane, locked 10 ticks out; the
 *       tip flashes 8 ticks before contact; she darts 12 blocks. Parry: no damage, she falls, 40 ticks at x1.5. Block:
 *       15% of the player's health through the guard. Hit: 30%. Below half with two or more players, a second lunge
 *       follows at the next player in turn (the lunge pair). The jar's own lunge goal is taken off her.</li>
 *   <li><b>The Salute</b> (at half health): 60 ticks planted in the hall, not to be hurt.</li>
 *   <li><b>The Tilt</b> (right after the Salute, then every 400 ticks; 500 alone): she rises to the far end of the hall,
 *       a horn; a 3-wide lane down the hall at the challenged player, shown the whole 40-tick tell; a charge at 1.5
 *       blocks a tick. Parry: she crashes, 80 ticks at x2. Block 20%, hit 35%. Whoever stands in the lane takes it;
 *       on a miss she wheels round for a shorter pass at the next player in turn, so someone always takes the Tilt.</li>
 * </ul>
 * Her blink, thunder crystal and melee stay the jar's. While she winds up, charges, salutes or lies off balance her own
 * AI is held (NoAI, flagged in her saved data so a save mid-charge never leaves her frozen) and this class moves her.
 */
public final class QueenFight {
    static final int LUNGE_WINDUP = 25, LUNGE_LOCK = 10, TILT_WINDUP = 40, TILT_REPASS = 20, SALUTE = 60;
    static final int LUNGE_EVERY = 60, LUNGE_SPREAD = 20, TILT_EVERY = 400, TILT_EVERY_SOLO = 500;
    static final double LUNGE_WIDTH = 1.5, LUNGE_REACH = 12, LUNGE_SPEED = 2, TILT_WIDTH = 3, TILT_SPEED = 1.5,
            TILT_REACH = 48;
    static final float LUNGE_HIT = 0.30f, LUNGE_BLOCKED = 0.15f, TILT_HIT = 0.35f, TILT_BLOCKED = 0.20f;
    static final int LUNGE_STAGGER = 40, TILT_STAGGER = 80;
    static final float LUNGE_TAKEN = 1.5f, TILT_TAKEN = 2f;
    private static final String FROZEN = "exile_compat.queen_frozen";

    /** One queen's fight. */
    static final class Fight {
        final ChallengeOrder<UUID> order = new ChallengeOrder<>();
        QueenCharge charge;
        long staggerUntil, saluteUntil, nextLunge, nextTilt;
        float taken = 1;
        boolean late;
        /** The second lunge of a pair, at the next player in turn, thrown once the first resolves. */
        UUID pairNext;
    }

    private static final Map<Mob, Fight> FIGHTS = new WeakHashMap<>();

    private QueenFight() {}

    /** Takes the jar's lunge and her damage-led target goals off a queen; the turn order picks her target. */
    public static void retarget(GoalSelector goals, GoalSelector targets) {
        goals.removeAllGoals(g -> g.getClass().getName().endsWith("AbstractValkyrie$LungeGoal"));
        targets.removeAllGoals(g -> true);
    }

    /** Her damage taken: none in the Salute, more while she is off balance. */
    public static float taken(Mob q, float amount) {
        Fight f = FIGHTS.get(q);
        if (f == null) return amount;
        long now = q.level().getGameTime();
        if (now < f.saluteUntil) return 0;
        return now < f.staggerUntil ? amount * f.taken : amount;
    }

    /** The fight is over (won, lost or reset): her own AI comes back. */
    public static void end(Mob q) {
        FIGHTS.remove(q);
        thaw(q);
        q.setTarget(null);
    }

    /** Each server tick of a queen, after the jar's own tick. */
    public static void tick(Mob q, boolean fighting, AABB bounds) {
        if (!(q.level() instanceof ServerLevel level)) return;
        Fight f = FIGHTS.get(q);
        if (!fighting || !q.isAlive()) {
            if (f != null) end(q);
            else thaw(q);
            return;
        }
        long now = level.getGameTime();
        if (f == null) {
            thaw(q);
            f = new Fight();
            f.nextLunge = now + 40;
            FIGHTS.put(q, f);
        }
        AABB hall = bounds != null ? bounds.inflate(1) : q.getBoundingBox().inflate(24, 12, 24);
        List<ServerPlayer> here = level.getEntitiesOfClass(ServerPlayer.class, hall, QueenFight::fighter);
        f.order.sync(here.stream().map(Entity::getUUID).toList());
        if (here.isEmpty()) {
            f.charge = null;
            if (now >= f.staggerUntil) thaw(q);
            return;
        }
        if (now % 4 == 0) QueenCues.marks(level, f.order, now);
        if (now < f.staggerUntil || now < f.saluteUntil) {
            freeze(q);
            return;
        }
        f.taken = 1;
        if (!f.late && q.getHealth() <= q.getMaxHealth() / 2) {
            f.late = true;
            f.charge = null;
            f.saluteUntil = now + SALUTE;
            f.nextTilt = f.saluteUntil;
            QueenCharge.ground(level, q);
            QueenCues.salute(level, q);
            freeze(q);
            return;
        }
        if (f.charge != null) {
            advance(level, q, f, hall, now);
            return;
        }
        thaw(q);
        ServerPlayer challenged = player(level, f.order.current());
        if (challenged == null) return;
        q.setTarget(challenged);
        if (f.late && now >= f.nextTilt) {
            f.nextTilt = now + (f.order.size() == 1 ? TILT_EVERY_SOLO : TILT_EVERY);
            f.charge = QueenCharge.tilt(level, q, challenged, hall, TILT_WINDUP, true, 1);
            freeze(q);
            return;
        }
        if (now < f.nextLunge) return;
        boolean second = f.pairNext != null;
        ServerPlayer target = second ? player(level, f.pairNext) : challenged;
        if (target == null) {
            f.pairNext = null;
            return;
        }
        // Out of reach she waits for the challenged player (her own flight and blink bring her in); a pair's second
        // lunge out of reach is dropped.
        if (q.distanceTo(target) > LUNGE_REACH + 2) {
            if (second) f.pairNext = null;
            return;
        }
        f.pairNext = !second && f.late && f.order.size() > 1 ? f.order.after(1) : null;
        f.nextLunge = now + (f.late ? LUNGE_EVERY : LUNGE_EVERY + q.getRandom().nextInt(LUNGE_SPREAD + 1));
        f.charge = QueenCharge.lunge(level, q, target);
        freeze(q);
    }

    private static void advance(ServerLevel level, Mob q, Fight f, AABB hall, long now) {
        freeze(q);
        QueenCharge c = f.charge;
        ServerPlayer met = c.step(level, q, hall, player(level, c.at), QueenFight::fighter);
        if (met != null) {
            resolve(level, q, f, c, met, now);
        } else if (c.over()) {
            missed(level, q, f, c, hall);
        }
    }

    /** She reached a player: the parry window decides. */
    private static void resolve(ServerLevel level, Mob q, Fight f, QueenCharge c, ServerPlayer p, long now) {
        f.charge = null;
        Outcome o = ParryWindow.judge(p, q.position(), now);
        if (o == Outcome.PARRY) {
            com.cybersicilian.exile_core.skills.WarriorPerks.parried(p);
            f.staggerUntil = now + (c.tilt ? TILT_STAGGER : LUNGE_STAGGER);
            f.taken = c.tilt ? TILT_TAKEN : LUNGE_TAKEN;
            QueenCharge.thrownOff(level, q, c.dir);
            QueenCues.parried(level, q, p, c.tilt);
        } else {
            float max = p.getMaxHealth();
            ParryWindow.strike(p, q, o, max * (c.tilt ? TILT_HIT : LUNGE_HIT), max * (c.tilt ? TILT_BLOCKED : LUNGE_BLOCKED));
            p.knockback(o == Outcome.BLOCK ? 0.8 : 0.5, -c.dir.x, -c.dir.z);
            p.hurtMarked = true;
        }
        afterLunge(f, c, now);
    }

    /** She ran the lane and met no one. */
    private static void missed(ServerLevel level, Mob q, Fight f, QueenCharge c, AABB hall) {
        f.charge = null;
        if (c.tilt && c.passes < Math.max(1, f.order.size())) {
            ServerPlayer next = player(level, f.order.pass());
            if (next != null) f.charge = QueenCharge.tilt(level, q, next, hall, TILT_REPASS, false, c.passes + 1);
            return;
        }
        afterLunge(f, c, level.getGameTime());
    }

    /** A lunge at the challenged player counts against their turns; a waiting pair lunge follows at once. */
    private static void afterLunge(Fight f, QueenCharge c, long now) {
        if (c.tilt) return;
        if (c.at.equals(f.order.current())) f.order.took();
        if (f.pairNext != null) f.nextLunge = now + 1;
    }

    static boolean fighter(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative();
    }

    static ServerPlayer player(ServerLevel level, UUID id) {
        return id == null || !(level.getPlayerByUUID(id) instanceof ServerPlayer p) || !fighter(p) ? null : p;
    }

    /** Holds her own AI while this class moves her; flagged so a save never keeps her frozen. */
    static void freeze(Mob q) {
        if (!q.isNoAi()) {
            q.setNoAi(true);
            q.getPersistentData().putBoolean(FROZEN, true);
        }
        q.setDeltaMovement(Vec3.ZERO);
    }

    static void thaw(Mob q) {
        if (q.getPersistentData().getBoolean(FROZEN)) {
            q.getPersistentData().remove(FROZEN);
            q.setNoAi(false);
        }
    }

    /** The nearest of {@code ps} to {@code q}. */
    static ServerPlayer nearest(Mob q, List<ServerPlayer> ps) {
        return ps.stream().min(Comparator.comparingDouble(q::distanceToSqr)).orElse(null);
    }
}
