package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.function.Consumer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * How a parted boss moves on what its lost limbs leave it (Ian, 2026-12-07: "damaging boss parts and removing them
 * really should affect how it moves ... destroying the slag regent's feet should cause it to fall over and crawl. I want
 * you to pay a lot of attention to detail to this"). Its {@link Limbs.Stance}, from its broken zones, decides:
 * <ul>
 *   <li><b>On a knee</b> (one leg lost): it hobbles, pushing off its good foot with the stump's knee dragging and the
 *   arm on the lost side planted as a crutch ({@link Kneel}). Its foot stays where it planted it: the body comes forward
 *   only while the foot pushes, by exactly the clip's stride ({@link Fall#hobble}), and waits on its knee while the foot
 *   steps through. It turns slower ({@link #KNEEL_TURN}) and can't jump.</li>
 *   <li><b>Fallen</b> (both legs lost, a biped that {@link Limbs.Builder#falls falls}): it sways on its stumps and
 *   topples onto its face ({@link Fall}). Where it will land is marked on the floor from the break, and whoever is
 *   still there when it hits takes the weight ({@link #landing}). It lies {@code downed}, starting nothing, then pushes
 *   itself up onto its arms and crawls: an arm reaches, plants and hauls the body up to it, then the other, the body
 *   lurching forward a haul at a time by exactly what the planted hand slides back ({@link Fall#crawl}); an arm lost is
 *   a haul lost. It turns slowly on its arms ({@link #PRONE_TURN}), shoves no one and is shoved by no one, steps up no
 *   more than a block, and its box is as low as it lies ({@link #dimensions}). It strikes only from the floor
 *   ({@link #STRIKE}).</li>
 *   <li><b>Sagging</b> (a many-legged body that doesn't kneel, some of its legs lost): it lists toward the side it
 *   lost them on, sinks toward the floor and, with too many gone, lies on its belly or rolls onto that side, dragged by
 *   the legs it has left ({@link Sag}, #2737).</li>
 * </ul>
 * The body is turned whole on every client and on the server's hitboxes alike ({@link #turn}), so a hitbox lies where
 * its part is drawn. The clips are {@code tools/textures/kneel.py}'s and {@code gait.py}'s.
 */
public final class Gait {
    public static final String TOPPLE = "topple", DOWNED = "downed", PUSH_UP = "push_up", PRONE = "prone",
            CRAWL = "crawl", LIE = "lie", TRAIL = "trail", STRIKE = "prone_strike";
    /** Ticks from the strike from the floor's cue to its blow: its clip's impact frame (gait.py {@code LANDS}). */
    public static final int STRIKE_TELL = 20;
    /** Degrees a tick it can turn: hobbling on a knee, and hauling itself round on its arms. */
    public static final float KNEEL_TURN = 7.0F, PRONE_TURN = 2.5F;
    /**
     * Ticks since it last came forward that it still counts as coming forward, so a pause between hauls holds the
     * stride; longer where its stride waits longer ({@link #still}).
     */
    public static final int STILL = 10;
    /** The most ticks still it counts: long past any stride's wait. */
    private static final int RESTING = 1000;
    /** The share of its attack damage the falling body deals whoever it lands on. */
    private static final float LANDING = 0.6F;

    private final LivingEntity mob;
    private final Parted parted;
    private final GameClock fell;
    private Limbs.Stance stance = Limbs.Stance.STAND, before = Limbs.Stance.STAND;
    private int sinceMoved = RESTING;
    private boolean lay;
    /** How its many legs' losses hang its body ({@link Sag}), eased a tick at a time; null before its first tick. */
    private @Nullable Sag.Pose sag, sagO;

    /** When it fell (game time), synced; {@link #NEVER} while it hasn't (or loaded fallen: it lies propped). */
    public interface GameClock {
        long fellAt();
    }

    public static final long NEVER = Long.MIN_VALUE;

    public <T extends LivingEntity & Parted> Gait(T mob, GameClock fell) {
        this.mob = mob;
        this.parted = mob;
        this.fell = fell;
    }

    public Limbs.Stance stance() {
        return parted.limbs().stance(parted.parts());
    }

    public boolean prone() {
        return stance() == Limbs.Stance.PRONE;
    }

    /** The model's gait file, or null. */
    public @Nullable Fall shape() {
        return Fall.of(parted.parts().spec().model());
    }

    /** Ticks since it fell ({@code partial} into this one), or a long time when it was loaded fallen. */
    public float sinceFell(float partial) {
        long at = fell.fellAt();
        return at == NEVER ? 1.0E6F : mob.level().getGameTime() - at + partial;
    }

    /** Whether it lies or crawls: past the fall, pushed up onto its arms. */
    public boolean risen() {
        return prone() && sinceFell(0) >= Fall.RISEN;
    }

    /** Whether it lies on the floor at all (from the impact on): its box is as low as it lies. */
    public boolean lying() {
        return prone() && sinceFell(0) >= Fall.IMPACT;
    }

    /** Whether it is coming forward (or has, within {@link #still} ticks): its crawl or hobble holds its stride. */
    public boolean moving() {
        return sinceMoved < still();
    }

    /**
     * Ticks still it still counts as coming forward: {@link #STILL}, or past the longest wait in the stride it is on (a
     * hobble waits on its knee while the foot steps through, up to 35 ticks; #2738), so a wait never reads as a stop and
     * its clips don't stutter from hobble to kneel and back.
     */
    public int still() {
        Fall.Stride stride = stride();
        return stride == null ? STILL : Math.max(STILL, stride.pause() + 2);
    }

    /** The pitch of its fallen body this frame, degrees forward (0 unless it has fallen). */
    public float pitch(float partial) {
        Fall shape = shape();
        if (shape == null || !prone() || !shape.lies()) return 0.0F;
        return shape.pitch(sinceFell(partial), mob.isDeadOrDying() ? mob.deathTime + partial : -1.0F);
    }

    /** How far down onto its stumps it has dropped: 1, or less in the first ticks of a fall from standing. */
    public float drop(float partial) {
        if (before != Limbs.Stance.STAND) return 1.0F;
        float t = sinceFell(partial) / Fall.DROP;
        return t >= 1.0F ? 1.0F : t * t;
    }

    /**
     * {@code local} (model blocks, GeckoLib's space: y up, front -z) as its fallen body puts it, or as it is while it
     * stands or kneels: the turn its hitboxes take, as its model is drawn ({@code BossGeoRenderer}).
     */
    public Vec3 turn(Vec3 local, float partial) {
        Fall shape = shape();
        if (shape != null && prone() && shape.lies()) return shape.apply(local, pitch(partial), drop(partial));
        Sag.Pose hang = sag(partial);
        return hang.none() ? local : hang.apply(local); // many legs lost: it lists, sags or lies on its side (#2737)
    }

    /**
     * How its lost legs hang its body this frame ({@link Sag}): eased toward what they leave it, so a leg snapping off
     * drops it over a few ticks rather than at once; the same on every client and on the server's hitboxes.
     */
    public Sag.Pose sag(float partial) {
        if (sag == null || sagO == null) return Sag.target(parted);
        return sagO.toward(sag, partial);
    }

    /** Whether {@code target} lies within {@code half} degrees of its facing: fallen, it strikes only where it faces. */
    public boolean ahead(net.minecraft.world.entity.Entity target, float half) {
        float yaw = (float) (Mth.atan2(target.getZ() - mob.getZ(), target.getX() - mob.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        return Math.abs(Mth.wrapDegrees(yaw - mob.yBodyRot)) <= half;
    }

    /** Both sides, every tick: its stance's changes, its box, and whether it is coming forward. */
    public void tick() {
        Limbs.Stance now = stance();
        if (now != stance) {
            before = stance;
            stance = now;
        }
        boolean lies = lying();
        if (lies != lay) {
            lay = lies;
            mob.refreshDimensions();
        }
        Sag.Pose target = Sag.target(parted);
        sagO = sag == null ? target : sag;
        sag = sag == null ? target : sag.toward(target, Sag.EASE);
        sinceMoved = Mth.lengthSquared(mob.getX() - mob.xo, mob.getZ() - mob.zo) > 1.0E-5 ? 0 : Math.min(RESTING, sinceMoved + 1);
        if (mob.level() instanceof ServerLevel level && now != Limbs.Stance.STAND && moving()) scrape(level);
        if (mob.level() instanceof ServerLevel level && now == Limbs.Stance.STAND && sag.rests() && sinceMoved == 0
                && mob.tickCount % DRAG == 0) drag(level);
    }

    /** Ticks between the scrapes of a body dragged on its belly or side by the legs it has left. */
    private static final int DRAG = 8;

    /** Server: a many-legged body down on the floor ({@link Sag}) scrapes along it as its legs drag it: dust, low. */
    private void drag(ServerLevel level) {
        BossParts.Spec spec = parted.parts().spec();
        double w = mob.getBbWidth() * 0.4;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, spec.debris()), mob.getX(), mob.getY() + 0.1,
                mob.getZ(), 5, w, 0.05, w, 0.03);
        mob.playSound(spec.crack(), 0.6F, 0.45F + mob.getRandom().nextFloat() * 0.1F);
    }

    /** Its box: as low as its body lies, once it has hit the floor. */
    public EntityDimensions dimensions(EntityDimensions standing) {
        Fall shape = shape();
        if (shape == null || !lay) return standing;
        float height = Math.max(1.0F, shape.heightPropped / 16.0F * parted.parts().spec().scale());
        return standing.scale(1.0F, height / standing.height()).withEyeHeight(height * 0.8F);
    }

    /** Whether it walks as it always has: standing, or with no stride worked out for how it is (a biped on both knees). */
    public @Nullable Fall.Stride stride() {
        Fall shape = shape();
        if (shape == null) return null;
        return switch (stance()) {
            case STAND -> null;
            case KNEEL -> shape.hobble(parted.limbs().side(parted.parts()));
            case PRONE -> risen() ? shape.crawl() : null;
        };
    }

    /** Degrees a tick it can turn now. */
    public float turnLimit() {
        return switch (stance()) {
            case STAND -> 180.0F;
            case KNEEL -> KNEEL_TURN;
            case PRONE -> risen() ? PRONE_TURN * arms() : 0.0F;
        };
    }

    /** The share of its hauls its arms make: each arm lost is a haul lost. */
    private float arms() {
        int lost = parted.limbs().lost(parted.parts(), Limbs.Kind.ARM);
        return 1.0F / (1 << Math.min(2, lost));
    }

    /**
     * Server: its step this tick, in place of vanilla's. Fallen and not yet up on its arms, it lies where it fell. On a
     * stride worked out for it (a hobble, a crawl) it comes forward along its facing by exactly that stride's travel
     * this tick, whenever its move control wants it to go on, and turns no faster than {@link #turnLimit}. Otherwise
     * ({@code vanilla}) it walks as it always has.
     */
    public void travel(Vec3 input, Consumer<Vec3> vanilla) {
        float limit = turnLimit();
        if (limit < 180.0F) {
            float turn = Mth.clamp(Mth.wrapDegrees(mob.getYRot() - mob.yRotO), -limit, limit);
            mob.setYRot(mob.yRotO + turn);
            mob.setYBodyRot(mob.getYRot());
        }
        if (prone() && !risen()) {
            mob.setDeltaMovement(0.0, mob.getDeltaMovement().y, 0.0);
            vanilla.accept(Vec3.ZERO);
            return;
        }
        Fall.Stride stride = stride();
        if (stride == null) {
            vanilla.accept(input);
            return;
        }
        double step = 0.0;
        if (input.z > 1.0E-3 && mob.onGround()) {
            step = stride.at(mob.level().getGameTime()) * parted.parts().spec().scale() * (prone() ? arms() : 1.0F);
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, mob.getYRot());
        mob.setDeltaMovement(ahead.x * step, mob.getDeltaMovement().y, ahead.z * step);
        vanilla.accept(Vec3.ZERO);
    }

    /**
     * Server: each haul (or push off the good foot) lands with a thud, and the body drags along the floor: dust of what
     * it is made of where it scrapes, and its hit sound, low.
     */
    private void scrape(ServerLevel level) {
        Fall.Stride stride = stride();
        if (stride == null || !stride.starts(level.getGameTime())) return;
        BossParts.Spec spec = parted.parts().spec();
        Vec3 ahead = Vec3.directionFromRotation(0.0F, mob.getYRot());
        double reach = prone() ? mob.getBbWidth() * 0.6 : mob.getBbWidth() * 0.3;
        Vec3 at = mob.position().add(ahead.scale(reach));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, spec.debris()), at.x, at.y + 0.1, at.z,
                prone() ? 14 : 6, mob.getBbWidth() * 0.3, 0.05, mob.getBbWidth() * 0.3, 0.05);
        mob.playSound(spec.crack(), prone() ? 1.6F : 1.0F, 0.5F + mob.getRandom().nextFloat() * 0.1F);
        if (prone()) BossImpact.shake(level, at, 10.0, 0.15F, 4);
    }

    /**
     * Where its body will lie once it has fallen: along its facing, centred on it, as long as it lies and as wide as its
     * box, on the floor. Marked from the break, and whoever is in it when it hits takes the weight ({@link #land}).
     */
    public Vec3[] landing() {
        Fall shape = shape();
        double half = (shape == null ? 3.0 : shape.length / 32.0 * parted.parts().spec().scale());
        Vec3 ahead = Vec3.directionFromRotation(0.0F, mob.yBodyRot).scale(half);
        return new Vec3[]{mob.position().subtract(ahead), mob.position().add(ahead)};
    }

    /**
     * Server: its body hits the floor. Everyone under it is hit for {@link #LANDING} of its attack damage and shoved out
     * to the nearer side; the floor shakes, and what it is made of bursts out along its length.
     */
    public void land(ServerLevel level, float attack) {
        Vec3[] ends = landing();
        Vec3 along = ends[1].subtract(ends[0]);
        double length = along.length(), halfWidth = mob.getBbWidth() / 2.0 + 0.3;
        Vec3 dir = along.scale(1.0 / Math.max(1.0E-4, length));
        AABB box = new AABB(ends[0], ends[1]).inflate(halfWidth, 2.5, halfWidth);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != mob && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            Vec3 rel = e.position().subtract(ends[0]);
            double s = rel.x * dir.x + rel.z * dir.z;
            Vec3 side = new Vec3(rel.x - dir.x * s, 0.0, rel.z - dir.z * s);
            if (s < -0.5 || s > length + 0.5 || side.length() > halfWidth || e.getY() > mob.getY() + 2.5) continue;
            if (e.hurt(mob.damageSources().mobAttack(mob), attack * LANDING)) {
                Vec3 out = side.lengthSqr() < 1.0E-4 ? new Vec3(-dir.z, 0.0, dir.x) : side.normalize();
                e.push(out.x * 0.9, 0.35, out.z * 0.9);
                e.hurtMarked = true;
            }
        }
        BossParts.Spec spec = parted.parts().spec();
        for (int i = 0; i <= 6; i++) {
            Vec3 at = ends[0].add(along.scale(i / 6.0));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, spec.debris()), at.x, at.y + 0.2, at.z,
                    10, halfWidth * 0.5, 0.1, halfWidth * 0.5, 0.15);
        }
        Vec3 mid = ends[0].add(along.scale(0.5));
        BossImpact.shake(level, mid, 28.0, 0.75F, 18);
        level.playSound(null, mid.x, mid.y, mid.z, spec.shatter(), mob.getSoundSource(), 2.5F, 0.5F);
        level.playSound(null, mid.x, mid.y, mid.z, net.minecraft.sounds.SoundEvents.ANVIL_LAND, mob.getSoundSource(), 2.0F, 0.4F);
    }

    // -- the controllers that draw it --------------------------------------------------------------------------------

    /**
     * Client: the base controller's clip: standing or on a knee, {@code upright} (its idle and walk, or its brace and
     * crutch on a knee, {@link Kneel#base}); fallen, propped on its arms or crawling.
     */
    public static <T extends LivingEntity & GeoAnimatable & Parted> RawAnimation base(T mob, String model,
            AnimationState<T> state, RawAnimation idle, RawAnimation walk) {
        Gait gait = mob.gait();
        if (gait != null && gait.prone()) return gait.moving() ? clip(model, CRAWL, true) : clip(model, PRONE, true);
        RawAnimation kneeling = Kneel.base(mob, model, state);
        return kneeling != null ? kneeling : state.isMoving() ? walk : idle;
    }

    /**
     * Client: the controller that plays the fall itself, after the base controller and before the moves: the topple,
     * then lying downed, then the push up onto its arms; dead, it lies downed. A client that starts watching mid-fall
     * seeks the topple or push up to where the server has it ({@link SeekController}, #2738), so its hitboxes and its
     * drawn body agree.
     */
    public static <T extends LivingEntity & GeoAnimatable & Parted> AnimationController<T> fall(T mob, String model) {
        RawAnimation topple = clip(model, TOPPLE, false), downed = clip(model, DOWNED, true), push = clip(model, PUSH_UP, false);
        return new SeekController<>(mob, "fall", 4, name -> fallTick(mob.gait(), name), state -> {
            Gait gait = mob.gait();
            if (gait == null || !gait.prone()) return PlayState.STOP;
            float t = gait.sinceFell(0.0F);
            if (mob.isDeadOrDying() || t >= Fall.TOPPLE && t < Fall.RISE) return state.setAndContinue(downed);
            if (t < Fall.TOPPLE) return state.setAndContinue(topple);
            if (t < Fall.RISEN) return state.setAndContinue(push);
            return PlayState.STOP;
        });
    }

    /** Where the fall's one-shot {@code name} stands now ({@link StancePose}'s pins): the topple, or the push up. */
    private static double fallTick(@Nullable Gait gait, String name) {
        if (gait == null || !gait.prone()) return Double.NaN;
        float t = gait.sinceFell(0.0F);
        if (name.endsWith("." + TOPPLE)) return t;
        if (name.endsWith("." + PUSH_UP)) return t - Fall.RISE;
        return Double.NaN;
    }

    /** Client: the legs' controller for a fallen body, last: its thighs straight out behind, dragging as it crawls. */
    public static <T extends LivingEntity & GeoAnimatable & Parted> AnimationController<T> legs(T mob, String model) {
        RawAnimation lie = clip(model, LIE, true), trail = clip(model, TRAIL, true);
        return new WorldClockController<>(mob, "lie", 0, state -> {
            Gait gait = mob.gait();
            return gait == null || !gait.prone() ? PlayState.STOP : state.setAndContinue(gait.moving() ? trail : lie);
        });
    }

    private static final java.util.Map<String, RawAnimation> CLIPS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The model's clip {@code name}, looped or played once: one instance a clip, so a controller sees it unchanged. */
    static RawAnimation clip(String model, String name, boolean loop) {
        String id = "animation." + model + "." + name;
        return CLIPS.computeIfAbsent(id + (loop ? "@loop" : ""),
                k -> loop ? RawAnimation.begin().thenLoop(id) : RawAnimation.begin().thenPlay(id));
    }
}
