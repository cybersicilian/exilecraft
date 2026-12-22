package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.FxSwap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;

/**
 * Kaplan, Lieutenant of Einhar (docs/bosses/23-kaplan.md): a giant 38 blocks tall on the Great Span of his keep in
 * the Core, and the verb that beats him is dropping the floor under him. He kneels on the King's Bay until a player
 * steps onto the Span. Weapons wear him down to his phase's line (75%, 50%, 25%, then a hair above nothing) and no
 * further: there he is Unbowed, and only a Fall crosses it. A bay falling under one foot brings him low ({@link
 * #LOW_TICKS} ticks on his hand, {@link #LOW_COST} of his health, half again from every blow); under both feet, he
 * Falls into the lava: at his line that ends the phase (at the last line, the fight), above it it costs {@link
 * #FALL_COST} down to the line, and either way he climbs back onto the Span while the chains re-lay every gap but the
 * one he fell through. With nobody on the fight floor for {@link #IDLE_RESET} ticks he kneels again, healed to his
 * phase's top, and the Span is made whole.
 *
 * <p>Slice 1 (#1942): the floor ({@link SpanBays}, {@link SpanKey}), his stride ({@link KaplanStride}), the lines, brought
 * low, the Fall and the Climb, and the Axe's Felling Stroke. Slice 2 (not compiled): the Hand's Palm, Rake, Swat and
 * Ember Fan, the trespasser (a player on the dais turns him and walks him back, a stride each {@link
 * #TRESPASS_STRIDE} ticks), the Summons ({@link KaplanSummons}) and the ash hoist ({@link AshHoist}). Slice 3 (not
 * compiled): his three actors at once ({@link KaplanActors}: the {@link KaplanAxe Axe}'s strings, the {@link
 * KaplanHand Hand}'s Grab and Cage Throw, the {@link KaplanClamp Clamp}, the gaps' {@link GapSpouts spouts}), the
 * Ember Wake, the colliers' two jobs and the Bailey clamps' hearts ({@link KaplanAdds}), placed blocks charring
 * ({@link KaplanChar}), the {@link KaplanLastFall Last Fall} (at his last line he walks to the King's Bay, and when it
 * drops he hangs from the dais lip until his grip is broken), and the keep seating him ({@link KeepSeat}). In phase
 * 4 the fire on his back burns in the open and he takes {@link #BLAZE_TAKEN} from everything. His look (#2067) is a
 * GeckoLib model drawn at scale 2, its clips cued by {@link KaplanBody}, and his parts are {@link KaplanParts}.
 */
public class KaplanEntity extends PartedBoss implements GeoEntity, FxSwap {
    public static final float WIDTH = 10.0F;
    public static final float HEIGHT = 38.0F;
    static final BossParticles.Set FX = BossParticles.of("kaplan");

    public enum Mode { KNEEL, STAND, LOW, HAUL, FALLEN, CLIMB, HANG }

    static final int PHASES = 4;
    /** Ticks between strides, by phase. */
    static final int[] STRIDE_EVERY = {60, 50, 40, 30};
    static final int LOW_TICKS = 100;
    static final int HAUL_TICKS = 40;
    /** Ticks in the lava before he climbs, and the Climb up a pier on his axe. */
    static final int PIT_TICKS = 60;
    static final int CLIMB_TICKS = 100;
    static final float LOW_COST = 0.08F;
    static final float FALL_COST = 0.15F;
    static final float LOW_TAKEN = 1.5F;
    /** Phase 4, Blaze: the last of the clamp gone, he takes this from everything. */
    static final float BLAZE_TAKEN = 1.25F;
    static final int IDLE_RESET = 600;
    /** With a trespasser on the dais he strides back toward it this often. */
    static final int TRESPASS_STRIDE = 15;
    /**
     * Ticks from his rise to the end of his reveal ({@code kaplan_reveal}: 80 bpm, he rises on beat 12 of 17). He
     * kneels through its close shots and the pull-out that shows his size, and rises in its wide shot (Ian, 2026-12-04).
     */
    static final int RISE_TAIL = 75;
    /**
     * An on-band player's health at Act 10, what his blows are shares of (docs/bosses/README.md, AttackDirector: damage
     * as a share of band health is still to come there; this stands in until it does).
     */
    static final double BAND = 40.0;
    /** How far he turns a tick: he is slow to come round. */
    private static final float TURN = 4.0F;

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(KaplanEntity.class,
            EntityDataSerializers.INT);
    /** His feet for the renderer: the left's and the right's z from his own, and which is plunged (0 none, 1, 2). */
    private static final EntityDataAccessor<Vector3f> FEET = SynchedEntityData.defineId(KaplanEntity.class,
            EntityDataSerializers.VECTOR3);

    private @Nullable KaplanArena arena;
    private boolean settled;
    private final SpanBays bays = new SpanBays(this);
    private final KaplanStride stride = new KaplanStride();
    private final KaplanActors actors = new KaplanActors(this);
    private final KaplanLastFall last = new KaplanLastFall(this);
    private final KaplanSummons summons = new KaplanSummons(this);
    private final AshHoist hoist = new AshHoist(this);
    /** His smoke's colour, and Flared: a stoker's {@code smoke.flare(this)} (#1942), Clamp attacks' {@code flared}. */
    final KaplanSmoke smoke = new KaplanSmoke();
    /** Set as the first Fall ends phase 1: at that Climb he tears his left hand off the haft (KaplanBody.Cue.SHED). */
    private boolean shedAtClimb;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int timer;
    /** The foot plunged through a fallen bay while he is brought low, else -1. */
    private int lowFoot = -1;
    /** The bay he last went down with, left a gap at the Climb. */
    private int fellThrough = -1;
    private int strideIn = STRIDE_EVERY[0];
    private int idle;
    /** Ticks until he rises, while his reveal shows him kneeling; 0 once woken and waiting for it to start; -1 asleep. */
    private int riseIn = -1;
    /** True only while one of his own hits is landing: his health may not then go under his line. */
    private boolean clamping;
    /** Held still by a GameTest: no strides, no blows. */
    boolean still;

    public KaplanEntity(EntityType<? extends KaplanEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10, 72.0);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Solo max health 4850: the low end of its act's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06), before party scaling. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, BAND);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return KaplanParts.SPEC;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        KaplanParts.broken(this, zone, at);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, Mode.KNEEL.ordinal());
        builder.define(FEET, new Vector3f());
    }

    public Mode mode() {
        return Mode.values()[Math.floorMod(entityData.get(MODE), Mode.values().length)];
    }

    private void setMode(Mode mode) {
        entityData.set(MODE, mode.ordinal());
    }

    /** His left and right feet's z from his own, and which foot (1 left, 2 right) is plunged; for the renderer. */
    public Vector3f feet() {
        return entityData.get(FEET);
    }

    // ---- what his parts ask ----

    KaplanArena arena() {
        if (arena == null) throw new IllegalStateException("Kaplan has no arena yet");
        return arena;
    }

    /** For the GameTests: puts him in {@code phase} as a Fall at his line would. */
    void enterPhase(int phase) {
        setPhase(phase);
    }

    KaplanHand hand() {
        return actors.hand;
    }

    KaplanActors actors() {
        return actors;
    }

    KaplanLastFall last() {
        return last;
    }

    /** Planted on the King's Bay for the Last Fall: he won't step off it, and his actors throw what the stand asks. */
    boolean lastStand() {
        return last.standing();
    }

    /** Whether the Clamp may throw: on his feet or brought low (it is all he has then), not held by a reveal. */
    boolean clampActs() {
        return (mode() == Mode.STAND || mode() == Mode.LOW) && !revealing() && isAlive();
    }

    KaplanSummons summons() {
        return summons;
    }

    AshHoist hoist() {
        return hoist;
    }

    /** The trespasser: a living player on the dais, the nearest to the throne. Nobody passes to his master. */
    @Nullable Player trespasser(ServerLevel level) {
        Vec3 throne = arena().throne();
        return level.getEntitiesOfClass(Player.class, arena().dais(),
                        p -> p.isAlive() && !p.isSpectator() && !p.isCreative()).stream()
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(throne))).orElse(null);
    }

    SpanBays bays() {
        return bays;
    }

    KaplanStride stride() {
        return stride;
    }

    /** Whether the fight is on: keys may be cut. */
    boolean fighting() {
        return mode() != Mode.KNEEL;
    }

    /** Whether he may start or land a blow: on his feet, not held by a reveal. */
    boolean canAct() {
        return mode() == Mode.STAND && !revealing() && isAlive();
    }

    /** Where his feet are: on the deck, between them. */
    Vec3 feetAt() {
        return new Vec3(arena().x(), arena().walkY(), stride.z());
    }

    void windupFor(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    /** His line in this phase: weapons take him no lower. */
    float line() {
        return Math.max(1.0F, getMaxHealth() * (1.0F - 0.25F * phase()));
    }

    /** The top of this phase, healed back to at a reset. */
    float top() {
        return getMaxHealth() * (1.0F - 0.25F * (phase() - 1));
    }

    /** At his line: hits only spark. */
    public boolean unbowed() {
        return getHealth() <= line() + 0.01F;
    }

    /** Lays him out kneeling on the King's Bay of {@code at}, its bays' timber noted as it stands. */
    void settle(ServerLevel level, KaplanArena at) {
        arena = at;
        bays.settle(level, at);
        stride.kneel(at);
        settled(level);
        bays.pinAll(level);
        place();
    }

    /** What every settling does, new or loaded: the cages and the lip noted, his passing parts at rest, the seal set. */
    private void settled(ServerLevel level) {
        actors.settle(level, arena());
        last.settle(level, arena());
        // His passing parts lie at rest; loaded mid-hang, his grips stay as the save left them.
        if (mode() == Mode.HANG) parts().shatter(KaplanHand.HOLD_ZONE, true);
        else KaplanParts.rest(parts());
        // The Hollow seal stands round the Pit Hall and the Bailey together, as the gatehouse's portcullis would.
        seal.anchorAt(arena().sealCentre());
        seal.setRadius(KaplanArena.SEAL_RADIUS);
        settled = true;
    }

    // ---- the fight ----

    /**
     * His rise is timed inside his reveal, and the reveal holds him ({@link #isImmobile}: no AI step runs), so its
     * count is kept here. Counted in {@link #customServerAiStep} it only began when the reveal ended, and he rose a
     * reveal's length late (a GameTest with a watcher near timed out on its knee, 2026-12-14).
     */
    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level && isAlive() && riseIn > 0 && --riseIn == 0) rise(level);
        super.aiStep();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (!settled) {
            if (arena == null) {
                settle(level, KaplanArena.kneelingAt(position()));
            } else {
                bays.settle(level, arena);
                settled(level);
            }
        }
        KaplanArena at = arena();
        bays.tick(level);
        if (fighting()) actors.always(level);
        if (tickCount % 40 == 0) bays.pinAll(level);
        int down = stride.tick(at);
        if (down >= 0) footfall(level, down);
        switch (mode()) {
            case KNEEL -> {
                if (tickCount % 10 == 0 && !level.getEntitiesOfClass(Player.class, at.overSpan(),
                        p -> p.isAlive() && !p.isSpectator()).isEmpty()) {
                    wake();
                }
            }
            case STAND -> fight(level);
            case LOW -> {
                if (--timer <= 0) {
                    setMode(Mode.HAUL);
                    timer = HAUL_TICKS;
                    BossSound.play(level, position(), "entity.kaplan.climb", 4.0F, 0.4F);
                }
            }
            case HAUL -> {
                if (--timer <= 0) {
                    stride.plantOn(standingBay());
                    lowFoot = -1;
                    setMode(Mode.STAND);
                    strideIn = strideEvery();
                }
            }
            case FALLEN -> {
                if (--timer <= 0) {
                    setMode(Mode.CLIMB);
                    timer = CLIMB_TICKS;
                    bays.relayAllBut(level, fellThrough);
                }
            }
            case CLIMB -> {
                if (--timer <= 0) climbed(level);
            }
            case HANG -> {
                if (last.tickHang(level)) hurt(damageSources().genericKill(), Float.MAX_VALUE); // he lets go
            }
        }
        place();
        if (mode() != Mode.KNEEL) hoist.tick(level);
        if (mode() != Mode.KNEEL && tickCount % 20 == 0) watchFloor(level);
        entityData.set(FEET, new Vector3f((float) (stride.footZ(0) - stride.z()), (float) (stride.footZ(1) - stride.z()),
                lowFoot + 1));
    }

    /**
     * The fight starts: a player stepped onto the Span, or struck him where he knelt. The first time, his reveal plays
     * and he stays on his knee until {@link #onReveal} times his rise; after that he rises at once. The operators'
     * {@code /exile boss kaplan} calls it on the Kaplan in his keep.
     */
    public void wake() {
        if (mode() != Mode.KNEEL || riseIn >= 0 || !(level() instanceof ServerLevel level)) return;
        idle = 0;
        riseIn = 0;
        reveal();
        if (!revealing()) rise(level);
    }

    /**
     * His reveal starts, {@code ticks} long as the longest watcher sees it: he rises {@link #RISE_TAIL} before its end.
     * A reveal nobody watches has no length ({@code ticks} 0: no player near enough, or no scene), and he rises on the
     * spot. Counting one more tick left him woken, on his knee and not revealing for a tick: unhurt, his keys uncut and
     * no bay able to take him down (six GameTests that waited for the reveal's end acted in that tick, 2026-12-15).
     */
    @Override
    protected void onReveal(int ticks) {
        if (ticks <= 0 && level() instanceof ServerLevel level) {
            if (mode() == Mode.KNEEL) rise(level);
            return;
        }
        riseIn = Math.max(1, ticks - RISE_TAIL);
    }

    private void rise(ServerLevel level) {
        riseIn = -1;
        setMode(Mode.STAND);
        strideIn = strideEvery();
        KaplanBody.cue(this, KaplanBody.Cue.RISE);
        BossSound.play(level, position().add(0, HEIGHT * 0.8, 0), "entity.kaplan.rise", 5.0F, 0.4F);
    }

    private void fight(ServerLevel level) {
        // A trespasser on the dais takes all of him: every actor aims at them and he strides back toward the throne.
        Player trespasser = trespasser(level);
        Player target = trespasser != null ? trespasser : pickTarget(level);
        if (trespasser != null) {
            setTarget(trespasser);
            strideIn = Math.min(strideIn, TRESPASS_STRIDE);
        }
        face(target);
        if (still || revealing()) return;
        // The Last Fall: at his last line he walks to the King's Bay and plants there, facing the gate.
        if (last.tick(level)) return;
        boolean lastFall = last.begun();
        // The Summons: planted to the throne, the Axe and the Hand still, until it is broken or the keep answers.
        if (!lastFall && summons.tick(level, trespasser != null,
                actors.axe.busy() || actors.hand.busy() || windingUp() || stride.stepping())) return;
        actors.onFeet(level, target);
        if (lastFall) return; // he won't step off it
        if (actors.axe.busy() || windingUp() || stride.stepping() || --strideIn > 0) return;
        strideIn = trespasser != null ? TRESPASS_STRIDE : strideEvery();
        if (target != null) {
            int toward = trespasser != null ? KaplanArena.KINGS_BAY : arena().nearestBay(target.getZ());
            int next = stride.next(toward > Math.max(stride.left(), stride.right()));
            if (bays.wary(next)) return; // Hollow: he has read the cut, and won't tread a bay with fewer than two keys
            stride.stride(bays, toward);
        }
    }

    private int strideEvery() {
        return STRIDE_EVERY[Math.max(0, Math.min(PHASES, phase()) - 1)];
    }

    /** The nearest player on the fight floor he can hurt, looked for twice a second. */
    private @Nullable Player pickTarget(ServerLevel level) {
        LivingEntity held = getTarget();
        if (tickCount % 10 == 0 || held == null || !held.isAlive()) {
            setTarget(level.getEntitiesOfClass(Player.class, arena().floor(),
                            p -> p.isAlive() && !p.isSpectator() && !p.isCreative()).stream()
                    .min(Comparator.comparingDouble(p -> p.distanceToSqr(this))).orElse(null));
        }
        return getTarget() instanceof Player p ? p : null;
    }

    /** Comes round toward the target, slowly; a wind-up holds its own facing. */
    private void face(@Nullable LivingEntity target) {
        if (target == null || windingUp()) return;
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        if (lastStand() && !arena().dais().contains(target.position())) want = 0.0F; // planted, he faces the gate
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    /** Stands him where his feet say: on the deck, or down in the lava and climbing out. */
    private void place() {
        if (arena == null) return;
        double y = arena.walkY();
        if (mode() == Mode.FALLEN) {
            y = arena.wadeY();
        } else if (mode() == Mode.CLIMB) {
            y = arena.wadeY() + (arena.walkY() - arena.wadeY()) * (1.0 - (double) timer / CLIMB_TICKS);
        } else if (mode() == Mode.HANG) { // by his hands from the dais lip, his hood and shoulders above it, facing the throne
            setPos(arena.x(), arena.walkY() - KaplanLastFall.HANG_DROP, arena.origin().getZ() + KaplanArena.DAIS_SOUTH + 5.0);
            setDeltaMovement(Vec3.ZERO);
            setYRot(180.0F);
            setYHeadRot(180.0F);
            setYBodyRot(180.0F);
            return;
        }
        setPos(arena.x(), y, stride.z());
        setDeltaMovement(Vec3.ZERO);
    }

    private void footfall(ServerLevel level, int foot) {
        KaplanArena at = arena();
        double x = at.x() + (foot == 0 ? -KaplanStride.FOOT_X : KaplanStride.FOOT_X);
        double z = stride.footZ(foot);
        BossSound.play(level, new Vec3(x, at.walkY(), z), "entity.kaplan.stride", 4.0F, 0.4F);
        level.sendParticles(FX.get("sawdust"), x, at.walkY() - 1.5, z, 20, 2.5, 0.1, 3.0, 0.02);
        if (mode() != Mode.STAND) return;
        // The Ember Wake, from phase 3: his footprints burn. Don't follow in his steps.
        if (phase() >= 3) actors.embers.footprint(level, new Vec3(x, at.walkY(), z));
        actors.kiln.footfall(level, at.bayAt(z)); // Dissonant's Kiln, phase 4: the bay he treads catches
        actors.axe.footfall(level, foot); // a Felling Run's footfall lands, and may tear a bay out under it
    }

    // ---- the floor under him ----

    /** A bay of the Span fell (its last key out, or a re-lay undone): him with it if he stood on it. */
    void bayFell(ServerLevel level, int bay) {
        switch (mode()) {
            case STAND -> {
                int feet = stride.feetOn(bay);
                if (feet == 2) {
                    fall(level, bay);
                } else if (feet == 1) {
                    bringLow(level, bay);
                }
            }
            case LOW, HAUL -> {
                if (bay == standingBay()) fall(level, bay);
            }
            default -> {
            }
        }
    }

    /** The bay under the foot he still stands on while brought low. */
    private int standingBay() {
        return lowFoot == 0 ? stride.right() : stride.left();
    }

    private void bringLow(ServerLevel level, int bay) {
        lowFoot = stride.left() == bay ? 0 : 1;
        setMode(Mode.LOW);
        timer = LOW_TICKS;
        cost(LOW_COST);
        actors.drop();
        summons.broken(level);
        BossSound.play(level, position().add(0, 8, 0), "entity.kaplan.low", 5.0F, 0.3F);
    }

    /** Down into the lava with bay {@code bay}: at his line the phase ends (the last, the fight), above it a price. */
    private void fall(ServerLevel level, int bay) {
        boolean atLine = unbowed();
        fellThrough = bay;
        lowFoot = -1;
        actors.drop();
        summons.broken(level);
        // The Last Fall: at his last line only the King's Bay going from under him ends it, and then he catches the
        // dais lip. Dropped anywhere else at that line, he goes down, climbs back and walks on to it.
        if (atLine && phase() >= PHASES && bay == KaplanArena.KINGS_BAY) {
            setMode(Mode.HANG);
            last.hang(level);
            return;
        }
        KaplanArena at = arena();
        double lava = at.walkY() + KaplanArena.WADE + 8;
        level.sendParticles(FX.get("lava_spark"), at.x(), lava, stride.z(), 240, 6.0, 4.0, 6.0, 0.6);
        Vec3 plunge = new Vec3(at.x(), at.walkY(), stride.z());
        BossSound.play(level, plunge, "entity.kaplan.plunge", 6.0F, 0.5F);
        BossSound.play(level, plunge, "entity.kaplan.lava_splash", 6.0F, 0.6F);
        if (atLine && phase() < PHASES) {
            setPhase(phase() + 1);
            KaplanParts.shed(parts(), phase());
            shedAtClimb = phase() == 2;
        } else {
            cost(FALL_COST);
        }
        setMode(Mode.FALLEN);
        timer = PIT_TICKS;
    }

    /** Out of the Pit and onto the Span: the northmost standing bays, from the dais. */
    private void climbed(ServerLevel level) {
        if (!stride.enter(arena(), bays)) {
            bays.restoreAll(level, true);
            stride.kneel(arena());
        }
        fellThrough = -1;
        setMode(Mode.STAND);
        strideIn = strideEvery();
        if (shedAtClimb) KaplanBody.cue(this, KaplanBody.Cue.SHED);
        shedAtClimb = false;
    }

    /** The hang ran out: he hauls himself up over {@code ticks} and stands on the Span again. */
    void hauledUp(ServerLevel level, int ticks) {
        fellThrough = -1;
        setMode(Mode.CLIMB);
        timer = ticks;
        BossSound.play(level, position().add(0, HEIGHT * 0.8, 0), "entity.kaplan.climb", 5.0F, 0.4F);
    }

    /** A share of his whole health, never past his line. */
    private void cost(float share) {
        setHealth(Math.max(line(), getHealth() - getMaxHealth() * share));
    }

    /** Nobody on the fight floor for long: he kneels again, healed to his phase's top, and the Span is whole. */
    private void watchFloor(ServerLevel level) {
        boolean anyone = !level.getEntitiesOfClass(Player.class, arena().floor(), p -> p.isAlive() && !p.isSpectator())
                .isEmpty();
        idle = anyone ? 0 : idle + 20;
        if (idle >= IDLE_RESET && mode() != Mode.FALLEN && mode() != Mode.CLIMB) reset(level);
    }

    void reset(ServerLevel level) {
        last.reset(level);
        bays.restoreAll(level, true);
        stride.kneel(arena());
        setMode(Mode.KNEEL);
        setHealth(top());
        actors.reset(level, true); // nothing in flight or burning; the cages hung and the clamps lit again
        summons.reset();
        hoist.reset();
        idle = 0;
        lowFoot = -1;
        fellThrough = -1;
        setTarget(null);
    }

    // ---- taking hits ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (!(level() instanceof ServerLevel level)) return false;
        Mode mode = mode();
        if (mode == Mode.KNEEL) {
            if (source.getEntity() instanceof Player) wake();
            return false;
        }
        if (mode == Mode.FALLEN || mode == Mode.CLIMB) return false;
        // Unbowed, a blow still lands where a part can break: the hand that holds a player, his grip on the lip.
        boolean gripped = mode == Mode.HANG || actors.hand.hold().holding();
        if ((unbowed() && !gripped) || amount <= 0.0F) { // at his line, or on the axe head: a clang
            spark(level, source);
            return false;
        }
        summons.struck(level, source, amount); // 6% to his head breaks the Summons
        actors.hand.struck(level, source, amount); // alone, a held player strikes their own way out
        if (mode == Mode.LOW) amount *= LOW_TAKEN;
        if (phase() >= PHASES) amount *= BLAZE_TAKEN;
        clamping = true;
        try {
            return super.hurt(source, amount);
        } finally {
            clamping = false;
        }
    }

    @Override
    public void setHealth(float health) {
        super.setHealth(clamping ? Math.max(health, line()) : health);
    }

    /** Unbowed: a hit only strikes sparks off him. */
    private void spark(ServerLevel level, DamageSource source) {
        Vec3 at = source.getSourcePosition() != null ? source.getSourcePosition() : position().add(0, HEIGHT / 2, 0);
        level.sendParticles(FX.get("ember"), at.x, at.y + 1, at.z, 8, 0.3, 0.3, 0.3, 0.1);
        BossSound.play(level, at, "entity.kaplan.clank", 0.6F, 1.6F);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level) || arena == null) return;
        bays.restoreAll(level, false);
        actors.reset(level, false); // the colliers leave; the cages hang again, dark
        last.fell(level); // the lip set back, and the keep's fire out with him
        if (KeepSeat.keeps(this)) KeepSeat.fell(level); // the keep seats him again in seven days
        // With his flag, so the Smoulder crystal tells his first Dissonant kill from a repeat.
        com.cybersicilian.exile_frontier.boss.Resonance.bossFell(level.getServer(), "boss/kaplan");
    }

    /** Let go of the lip, his death is the fall itself: the drop, the lava's column, the throne toppling after him. */
    @Override
    protected int deathTicks() {
        return last.stage() == KaplanLastFall.Stage.HANG ? KaplanLastFall.FALL : super.deathTicks();
    }

    @Override
    protected void deathBeat(int deathTime) {
        if (level() instanceof ServerLevel level && arena != null) last.deathBeat(level, deathTime);
    }

    @Override // his theme, on the reveal's 80 bpm clock (docs/music.md, B24; #2200)
    protected String musicTrack() { return "B24"; }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** He is seen whenever any of him is in view: his feet a bay either side of his middle, his axe at full reach. */
    @Override
    public AABB getBoundingBoxForCulling() {
        double reach = KaplanAxe.REACH + 8.0;
        return super.getBoundingBoxForCulling().inflate(reach, 4.0, reach);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (arena == null) return;
        tag.putLong("KaplanOrigin", arena.origin().asLong());
        tag.put("Span", bays.save());
        tag.put("Stride", stride.save());
        tag.putInt("Mode", mode().ordinal());
        tag.putInt("ModeTimer", timer);
        tag.putInt("LowFoot", lowFoot);
        tag.putInt("FellThrough", fellThrough);
        actors.save(tag);
        tag.put("LastFall", last.save());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("KaplanOrigin")) return;
        arena = new KaplanArena(BlockPos.of(tag.getLong("KaplanOrigin")));
        settled = false;
        bays.load(tag.getCompound("Span"), arena, BuiltInRegistries.BLOCK.asLookup());
        stride.load(tag.getCompound("Stride"), arena);
        setMode(Mode.values()[Math.floorMod(tag.getInt("Mode"), Mode.values().length)]);
        timer = tag.getInt("ModeTimer");
        lowFoot = tag.getInt("LowFoot");
        fellThrough = tag.getInt("FellThrough");
        actors.load(tag, arena, BuiltInRegistries.BLOCK.asLookup());
        last.load(tag.getCompound("LastFall"), arena, BuiltInRegistries.BLOCK.asLookup());
    }

    // ---- his look (#2067) ----

    /** His feet's x either side of his middle (blocks), for the model's stride. */
    public static final float FOOT_X = (float) KaplanStride.FOOT_X;

    /**
     * Client, for {@code KaplanGeoModel}'s stride: each foot's z at the last tick and at this one, how high each is lifted
     * (0 to 1), and the tick they were read.
     */
    public final float[] drawnFeet = new float[8];

    @Override
    public void handleEntityEvent(byte id) {
        if (!KaplanBody.play(this, id) && !smoke.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MODE.equals(key) && level().isClientSide) KaplanBody.moded(this, mode());
    }

    /** Smoke is the phase, or Flared's brown-black ({@link KaplanSmoke}). */
    @Override
    public @Nullable String fxSwap(String effect) {
        return smoke.swap(this, effect);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        KaplanBody.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
