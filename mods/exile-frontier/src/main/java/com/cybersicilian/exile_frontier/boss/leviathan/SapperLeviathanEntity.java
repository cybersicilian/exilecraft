package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossLoot;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.SpinePath;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Sapper Leviathan, Last Heresy (docs/bosses/13-sapper-leviathan.md, #2999): a 48-block worm ringed in bronze
 * plates over raw seams, chained to the wall of its stall. Its verb is <b>make it overreach</b>: its plates part only
 * at full stretch, so draw its strike to the very end of its reach and cut the seams before it recoils.
 *
 * <p>Its box is its collar and head; its body is its part hitboxes ({@link LeviathanRig#PARTS}), the seams taking
 * nothing while shut ({@link #hurtPart}). Phase one ({@link LeviathanChained}): chained, lunging, sweeping, retching,
 * undermining and thrashing; each overreach pops a link. At half health the anchor scene ({@link #anchorScene}, 140
 * ticks, unhurt) tears its anchor from the wall. Phase two ({@link LeviathanLoose}): loose under the yard, breaching,
 * surfacing, whipping its chain, coiling and retching. In Dissonant phase three at a quarter: the tail's second maw
 * opens and it lunges with both. Its finisher is Taken Under ({@link LeviathanFinisher}); any open seam struck frees.
 *
 * <p>In the Stall ({@link LeviathanStall}, bound when the cask goes down the feed chute) the fight is the hangar's: who
 * is in the vault, the spoil that churns, slumps and refills, the anchor's wall slab as blocks, placed blocks broken by
 * its body, and a rearing lunge for whoever pillars up. Away from the Stall (an operator's call) it fights on open
 * floor with none of that. Its rings ride a {@link SpinePath} the collar draws while it crawls, lunges or swims, its
 * hitboxes with them ({@link #ride}); a clip that poses the whole body (a stretch, a sweep, a coil) takes over while it
 * plays. A broken plate looses two {@link PlateLouseEntity plate lice}, which crust a bare segment over again.
 */
public class SapperLeviathanEntity extends PartedBoss implements GeoEntity, BossLoot.Fight {
    public static final String FLAG = "boss/sapper_leviathan";
    /** Health shares where the chain breaks (phase two) and, in Dissonant, the second maw opens (phase three). */
    static final float LOOSE_AT = 0.5F, UNSEAM_AT = 0.25F;
    /** Who counts as in the vault: players this near its anchor. The Hollow seal's radius. */
    static final double PRESENT = 40.0, SEAL = 36.0;
    /** Ticks with nobody in the vault before it coils and heals 2% a second to the top of its phase. */
    static final int RESET = 200;
    static final float RESET_HEAL = 0.02F;

    /** Which seams are open, a bit a seam ({@link LeviathanRig#seam}), for its hitboxes here and its glow there. */
    private static final EntityDataAccessor<Integer> OPEN =
            SynchedEntityData.defineId(SapperLeviathanEntity.class, EntityDataSerializers.INT);
    /** Under the yard: its model sinks out of sight and its path's points are marked burrowed. */
    private static final EntityDataAccessor<Boolean> UNDER =
            SynchedEntityData.defineId(SapperLeviathanEntity.class, EntityDataSerializers.BOOLEAN);
    /** Its body behind the collar that the spine path carries, the path's step, and ticks the path leads after a move. */
    static final double BODY = 40.0, SPINE_STEP = 0.5;
    static final int LED = 8;

    /** Its blows, each its own damage type ({@code exile_frontier:sapper_leviathan_<name>}), for the death message. */
    enum Blow {
        LUNGE, SWEEP, RETCH, UNDERMINE, THRASH, SLAB, BREACH, SURFACE, WHIP, COIL;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("sapper_leviathan_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final LeviathanChain chain = new LeviathanChain();
    private final LeviathanChained chained = new LeviathanChained(this);
    private final LeviathanLoose loose = new LeviathanLoose(this);
    /** Its place in the Concord's fight, when the Muster Yard's dais has yoked it (#2074); idle otherwise. */
    private final com.cybersicilian.exile_frontier.boss.concord.Muster muster =
            new com.cybersicilian.exile_frontier.boss.concord.Muster(this,
                    com.cybersicilian.exile.rules.boss.ConcordRules.Engine.LEVIATHAN);
    /** Ticks its seams stay open; ticks a scene holds it unhurt (the anchor, the unseaming); ticks the vault is empty. */
    private int openFor, scene, empty;
    /** Its clods' bile slicks: where each lies and the game time it dries. */
    private final List<Slick> slicks = new ArrayList<>();
    /** The Stall it fights in, or null on open floor. */
    private @Nullable LeviathanStall stall;
    /** The path its collar draws (both sides, each from the collar's own place) and ticks left that it leads the body. */
    private final SpinePath spine = new SpinePath(SPINE_STEP, BODY + 4.0);
    private int ledFor;

    private record Slick(Vec3 at, long until) {}

    public SapperLeviathanEntity(EntityType<? extends SapperLeviathanEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
        setNoGravity(true);
    }

    /**
     * Act 9's second-wave boss, level 80, set as flat numbers until the first playtest. Its attack damage is the
     * Lunge's (35% of an on-band player's health), the unit its other blows are weighed in; armour 20 on its flesh,
     * the plates as their zones have them.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.FOLLOW_RANGE, 56.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OPEN, 0);
        builder.define(UNDER, false);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return LeviathanRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---- what its moves and parts ask ----

    LeviathanChain chain() {
        return chain;
    }

    LeviathanChained chained() {
        return chained;
    }

    LeviathanLoose loose() {
        return loose;
    }

    /** Its yoke into the Concord Engine (#2074). */
    public com.cybersicilian.exile_frontier.boss.concord.Muster muster() {
        return muster;
    }

    /**
     * The Concord chains it at its cradle: whole, phase one's kit, coiled {@link LeviathanChain#REST} out toward
     * {@code toward} (the spoil third). Called at each couple and recouple.
     */
    public void musterAnchor(Vec3 anchor, Vec3 toward) {
        dropBlows();
        chained.clear();
        if (level() instanceof ServerLevel level && loose.under()) loose.surfaceHere(level);
        loose.clear();
        if (openSeams() != 0) close();
        scene = 0;
        chain.mend(anchor, toward);
        if (phase() != 1) setPhase(1);
        place(chain.rest());
        face(chain.rest().add(chain.out()));
    }

    /** Called to the Muster Yard: it wakes in its bay with its own summon clip, while the Concord's scene holds it. */
    public void musterWake() {
        onReveal(0);
    }

    /** The Concord's reins: its lunges stop at {@code share} of its reach (1: unreined). */
    public void musterRein(double share) {
        chain.rein(share);
    }

    /** Stretched now, its seams open: caught so when the Concord's horn ends, it comes to the cradle too late. */
    public boolean stretched() {
        return openSeams() != 0;
    }

    /** Binds the fight to the Stall the cask was rolled into (null: open floor). */
    void bind(@Nullable LeviathanStall stall) {
        this.stall = stall;
    }

    @Nullable LeviathanStall stall() {
        return stall;
    }

    /** Under the yard (both sides: synced). */
    public boolean under() {
        return entityData.get(UNDER);
    }

    /** The path its collar has drawn (both sides). */
    public SpinePath spine() {
        return spine;
    }

    /** True while its body follows its path: it has just moved, and no stretch holds it out (both sides). */
    public boolean spineLed() {
        return ledFor > 0 && openSeams() == 0;
    }

    /**
     * Where a body bone's hitbox rides, in its own frame ({@link BossParts.Solver}): on the spine path at the bone's
     * place behind the collar while the path leads, where its clips pose it otherwise.
     */
    Vec3 ride(String bone, Vec3 posed) {
        double arc = LeviathanRig.arcOf(bone);
        if (arc < 0.0 || !spineLed()) return posed;
        Vec3 at = spine.at(arc);
        return new Vec3(at.x - getX(), posed.y, at.z - getZ()).yRot(yBodyRot * Mth.DEG_TO_RAD);
    }

    /** Where plate {@code i} is now: its hitbox, or its place on the path once the hitbox is gone (it broke). */
    Vec3 plateAt(int i) {
        String bone = LeviathanRig.plate(i);
        for (BossPartEntity<?> box : parts().hitboxes()) {
            if (box.bone().equals(bone)) return box.position();
        }
        Vec3 at = spine.at(LeviathanRig.arcOf(bone));
        return new Vec3(at.x, getY(), at.z);
    }

    /** The broken plate nearest {@code to} within {@code range}, or -1: the bare segment a louse makes for. */
    int barePlateNear(Vec3 to, double range) {
        int best = -1;
        double d = range * range;
        for (int i = 0; i < LeviathanRig.PLATES; i++) {
            if (!parts().broken(LeviathanRig.plate(i))) continue;
            double dd = plateAt(i).distanceToSqr(to);
            if (dd < d) {
                d = dd;
                best = i;
            }
        }
        return best;
    }

    /** A louse has clung to bare segment {@code i} long enough: it is crusted over, a plate again. */
    void crust(int i) {
        if (!parts().broken(LeviathanRig.plate(i))) return;
        parts().mend(LeviathanRig.plate(i));
        if (level() instanceof ServerLevel level) {
            Vec3 at = plateAt(i);
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_GRIT), at.x, at.y + 2.0, at.z, 20, 0.8, 0.6, 0.8, 0.05);
            LeviathanRig.sound(level, at, LeviathanRig.S_RECOIL, 2.0F, 1.4F);
        }
    }

    /** It breaks the yard's spoil at {@code at} (a burst, a breach's ring): a hole that fills again. Stall only. */
    void churn(Vec3 at, double radius) {
        if (stall != null && level() instanceof ServerLevel level) stall.churn(level, at, radius, 1);
    }

    /** The player who has pillared up over the yard long enough to draw a lunge, or null. */
    @Nullable Player pillared() {
        return stall != null && level() instanceof ServerLevel level ? stall.pillared(level) : null;
    }

    /** Its seams open now, a bit a seam (both sides: synced). */
    public int openSeams() {
        return entityData.get(OPEN);
    }

    /** Opens {@code mask}'s seams for {@code ticks}: it is stretched. Each opening plays its stretch clip. */
    void open(int mask, int ticks) {
        entityData.set(OPEN, mask);
        openFor = ticks;
        act(Act.STRETCH);
        if (level() instanceof ServerLevel level) {
            LeviathanRig.sound(level, position(), LeviathanRig.S_STRETCH, 4.0F, 0.8F);
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_BLOOD), getX(), getY() + 2.0, getZ(), 30, 6.0, 1.0, 6.0, 0.05);
        }
    }

    /** Its seams slam shut, front to back: the recoil. */
    void close() {
        if (openSeams() == 0) return;
        entityData.set(OPEN, 0);
        openFor = 0;
        act(Act.RECOIL);
        if (level() instanceof ServerLevel level) {
            LeviathanRig.sound(level, position(), LeviathanRig.S_RECOIL, 4.0F, 1.0F);
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_GRIT), getX(), getY() + 2.0, getZ(), 40, 6.0, 1.0, 6.0, 0.1);
        }
    }

    /** True while the anchor scene or the unseaming holds it: unhurt, starting nothing. */
    boolean inScene() {
        return scene > 0;
    }

    /** Where its jaws are: {@link LeviathanChain#HEAD} before its collar. */
    Vec3 maw() {
        return position().add(forward().scale(LeviathanChain.HEAD));
    }

    Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, getYRot()).multiply(1.0, 0.0, 1.0).normalize();
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Puts its collar at {@code at} (its feet on the yard's floor), out of the world's physics. */
    void place(Vec3 at) {
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** Players in the fight: within {@link #PRESENT} of its anchor (of itself, unanchored). */
    List<Player> players() {
        if (muster.on()) return muster.players();
        Vec3 c = chain.anchored() ? chain.anchor() : position();
        AABB in = stall != null ? stall.vault() : new AABB(c, c).inflate(PRESENT, 16.0, PRESENT);
        return level().getEntitiesOfClass(Player.class, in, p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    @Override
    public int fighters() {
        return Math.max(1, players().size());
    }

    /** A blow on {@code victim}: {@code weight} of the Lunge's damage, thrown {@code up} blocks and {@code away}. */
    boolean strike(LivingEntity victim, Blow blow, float weight, double up, @Nullable Vec3 from) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 push = Vec3.ZERO;
        if (from != null) {
            Vec3 d = LeviathanChain.flat(victim.position().subtract(from));
            if (d.lengthSqr() > 1.0E-4) push = d.normalize().scale(0.8);
        }
        if (up > 0.0 || push.lengthSqr() > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3, 0.0, 0.3)
                    .add(push.x, up > 0.0 ? 0.25 + up * 0.2 : 0.0, push.z));
            victim.hurtMarked = true;
        }
        return true;
    }

    /** Whoever stands on the strip from {@code from} along {@code fwd}, {@code length} long and {@code half} either side. */
    static boolean inStrip(Vec3 at, Vec3 from, Vec3 fwd, double length, double half) {
        Vec3 d = at.subtract(from);
        double along = d.x * fwd.x + d.z * fwd.z;
        double side = Math.abs(d.x * -fwd.z + d.z * fwd.x);
        return along >= 0.0 && along <= length && side <= half && Math.abs(d.y) < 4.0;
    }

    /** Its lane: from {@code from} to {@code to}, {@code half} either side, drawn in its tell dust. */
    static GroundLane lane(Vec3 from, Vec3 to, double half) {
        return new GroundLane(from, to, half, LeviathanRig.TELL);
    }

    /** A clod landed at {@code at}: a 2 × 2 slick of bile for {@link GorgeClod#SLICK} ticks. */
    void slick(Vec3 at) {
        if (slicks.size() < 64) slicks.add(new Slick(at, level().getGameTime() + GorgeClod.SLICK));
    }

    /** Its slicks drip and slow whoever wades one ({@link GorgeClod#SLOWED} ticks a step); dried ones go. */
    private void tickSlicks(ServerLevel level) {
        long t = level.getGameTime();
        slicks.removeIf(s -> s.until < t);
        if (t % 10 != 0) return;
        for (Slick s : slicks) {
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_BILE), s.at.x, s.at.y + 0.1, s.at.z, 2, 0.6, 0.02, 0.6, 0.0);
            AABB box = new AABB(s.at.x - 1.0, s.at.y - 0.5, s.at.z - 1.0, s.at.x + 1.0, s.at.y + 1.5, s.at.z + 1.0);
            for (Player p : level.getEntitiesOfClass(Player.class, box)) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, GorgeClod.SLOWED, 1));
            }
        }
    }

    /** How many fight it, for the plan's one-player and eight-player numbers. */
    int crowd() {
        return players().size();
    }

    // ---- blows on it ----

    /** A shut seam takes nothing (its hitbox refuses the blow); an open one any blow frees Taken Under's hold on. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        if (part instanceof BossPartEntity<?> box) {
            int seam = LeviathanRig.seamOf(box.bone());
            if (seam >= 0 && (openSeams() & 1 << seam) == 0) return false;
            if (seam >= 0 && !level().isClientSide) finisher().free(); // Taken Under: strike any open seam
        }
        return super.hurtPart(part, source, amount);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if ((scene > 0 || loose.under()) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (muster.refuses(source)) return false; // spent, kept out, or struck from outside the Muster Yard
        if (!level().isClientSide && !muster.on() && source.getEntity() instanceof LivingEntity by && chain.anchored()
                && (stall != null ? !stall.inVault(by.position())
                        : LeviathanChain.distance(by.position(), chain.anchor()) > PRESENT + 8.0)) {
            return false; // outside the vault: the Hollow seal makes the refusal plain
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ---- its fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (muster.idles(level)) return; // spent or kept out of the Concord's recouple: it lies in its third
        if (finisher().busy()) { // Taken Under: dragging them down stretches it, surface to maw
            if (openSeams() != LeviathanRig.ALL_SEAMS) entityData.set(OPEN, LeviathanRig.ALL_SEAMS);
            openFor = Math.max(openFor, 2);
        }
        if (openFor > 0 && --openFor == 0) close();
        chained.tickHazards(level);
        loose.tickHazards(level);
        tickSlicks(level);
        if (entityData.get(UNDER) != loose.under()) entityData.set(UNDER, loose.under());
        tickStall(level);
        if (scene > 0) {
            scene--;
            return;
        }
        if (!muster.on() && resetIfEmpty(level)) return; // mustered, the Concord resets the yard
        if (!windingUp() && muster.ownPhases()) phases(level);
        if (!muster.mayAct()) return; // the Concord's director: one wind-up at a time across its engines
        if (phase() == 1) chained.tick(level);
        else loose.tick(level);
    }

    /** Yoked into the Concord it fights under the Concord's bar and theme, and its finisher waits on the bedplate. */
    @Override
    protected String musicTrack() {
        return muster.on() ? null : super.musicTrack();
    }

    @Override
    protected boolean canFinish() {
        return muster.finishes() && super.canFinish();
    }

    /** The hangar's share of each tick: the spoil, the trench that slumps behind it, placed blocks its body breaks. */
    private void tickStall(ServerLevel level) {
        if (stall == null) return;
        stall.tick(level, this);
        if (ledFor > 0 && tickCount % 4 == 0) stall.slump(level, spine.at(12.0), chain.broken() ? -100.0 : chain.reach());
        if (tickCount % 5 == 0 && !loose.under()) {
            stall.breakPlaced(level, getBoundingBox().inflate(1.0));
            stall.breakPlaced(level, new AABB(maw(), maw()).inflate(2.0, 2.5, 2.0));
        }
    }

    /** Both sides, every tick: its collar draws its path, laid out straight again when it comes up somewhere else. */
    @Override
    public void tick() {
        Vec3 was = position();
        super.tick();
        Vec3 now = position();
        if (spine.empty() || now.distanceToSqr(spine.head()) > 36.0) spine.lay(now, forward().scale(-1.0), under());
        else spine.advance(now, under());
        if (now.distanceToSqr(was) > 0.0025) ledFor = LED;
        else if (ledFor > 0) ledFor--;
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() == 1 && share <= LOOSE_AT) setPhase(2);
        else if (phase() == 2 && share <= UNSEAM_AT && Resonance.dissonant(level.getServer())) setPhase(3);
    }

    /** Its phase changes are its set pieces: the anchor tearing out at half, the second maw at a quarter. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        chained.cancel();
        loose.cancel();
        if (openSeams() != 0) close();
        if (to == 2) anchorScene(level);
        else if (to == 3) unseam(level);
    }

    /**
     * The anchor (§ The memorable moment): one last chained lunge at the farthest player, eight links popping back
     * toward the wall, the anchor plate cracking out of a marked 9 × 5 footprint, the slab crashing into the yard, then
     * it pours into the floor, loose. {@link LeviathanRig#CHAIN_BREAK_TICKS} ticks, unhurt, nothing else lands.
     */
    private void anchorScene(ServerLevel level) {
        scene = LeviathanRig.CHAIN_BREAK_TICKS;
        Player far = null;
        for (Player p : players()) {
            if (far == null || LeviathanChain.distance(p.position(), chain.anchor()) > LeviathanChain.distance(far.position(), chain.anchor())) far = p;
        }
        if (far != null) {
            face(far.position());
            place(chain.stop(far.position()).subtract(chain.toward(far.position()).scale(LeviathanChain.HEAD)));
        }
        act(Act.CHAIN_BREAK);
        LeviathanRig.sound(level, position(), LeviathanRig.S_TAUT, 5.0F, 0.6F);
        for (int i = 0; i < 8; i++) {
            final int link = i;
            windup(20 + i * 8, null, () -> {
                Vec3 at = chain.anchor().add(chain.toward(position()).scale(LeviathanChain.CHAIN * (1.0 - link / 8.0)));
                level.sendParticles(LeviathanRig.fx(LeviathanRig.P_CHAIN), at.x, at.y + 0.5, at.z, 24, 0.4, 0.3, 0.4, 0.25);
                LeviathanRig.sound(level, at, LeviathanRig.S_LINK_POP, 3.0F + link * 0.3F, 0.6F + link * 0.08F);
            });
        }
        Vec3 slabFrom = chain.anchor(), slabTo = chain.anchor().add(chain.out().scale(9.0));
        windup(60, null, () -> windup(40, lane(slabFrom, slabTo, 2.5), () -> {
            for (Player p : players()) {
                if (inStrip(p.position(), slabFrom, chain.out(), 9.0, 2.5)) strike(p, Blow.SLAB, 1.1F, 0.5, slabFrom);
            }
            if (stall != null) stall.tear(level); // the wall round the anchor, laid flat in its footprint
            LeviathanRig.sound(level, slabTo, LeviathanRig.S_ANCHOR, 5.0F, 0.5F);
            Vec3 mid = slabFrom.add(slabTo).scale(0.5);
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_DUST), mid.x, mid.y + 0.5, mid.z, 80, 3.0, 0.5, 2.0, 0.08);
            BossImpact.shake(level, mid, 40.0, 0.8F, 30);
        }));
        windup(LeviathanRig.CHAIN_BREAK_TICKS, null, () -> {
            chain.snap();
            loose.dive(level);
        });
    }

    /** Dissonant at a quarter: the tail's bronze wire bursts and the second maw opens. Unhurt for its clip. */
    private void unseam(ServerLevel level) {
        scene = LeviathanRig.UNSEAM_TICKS;
        loose.surfaceHere(level);
        act(Act.UNSEAM);
        LeviathanRig.sound(level, position(), LeviathanRig.S_UNSEAM, 5.0F, 1.0F);
    }

    /**
     * Nobody in the vault for {@link #RESET} ticks: it coils (in its stall while chained, in the yard once loose) and
     * heals {@link #RESET_HEAL} a second to the top of its phase. The summon is spent only on a kill.
     */
    private boolean resetIfEmpty(ServerLevel level) {
        if (!chain.anchored()) return false;
        empty = players().isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (empty == RESET) {
            dropBlows();
            chained.cancel();
            loose.cancel();
            if (!chain.broken()) {
                place(chain.rest());
                face(chain.rest().add(chain.out()));
            } else {
                loose.surfaceHere(level);
            }
            if (stall != null) stall.settle(level); // the yard settles, the wall stands again
        }
        float top = getMaxHealth() * (phase() == 1 ? 1.0F : phase() == 2 ? LOOSE_AT : UNSEAM_AT);
        if (tickCount % 20 == 0 && getHealth() < top) setHealth(Math.min(top, getHealth() + getMaxHealth() * RESET_HEAL));
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_GRIT), at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.2);
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_BLOOD), at.x, at.y, at.z, 16, 0.6, 0.6, 0.6, 0.05);
        if (zone.equals(LeviathanRig.GOAD)) LeviathanRig.sound(level, at, LeviathanRig.S_GOAD, 4.0F, 0.5F);
        if (zone.startsWith("plate_")) looseLice(level, at);
        reel(8);
    }

    /** A plate broke: two lice scuttle out of the seam under it, {@link PlateLouseEntity#CAP} out at most. */
    private void looseLice(ServerLevel level, Vec3 at) {
        int out = level.getEntitiesOfClass(PlateLouseEntity.class, getBoundingBox().inflate(64.0), PlateLouseEntity::isAlive).size();
        for (int i = 0; i < 2 && out + i < PlateLouseEntity.CAP; i++) {
            PlateLouseEntity.loose(level, this, at.add(getRandom().nextDouble() - 0.5, 0.0, getRandom().nextDouble() - 0.5));
        }
    }

    /** It rises out of the spoil at its anchor's end over 100 ticks, held still while the bar fills. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < LeviathanRig.SUMMON_TICKS) windup(LeviathanRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        if (muster.holdsDeath()) return; // its share of the Concord's bar is spent: it lies spent, and drops nothing
        super.die(source);
        if (level() instanceof ServerLevel server) {
            chained.clear();
            loose.clear();
            if (stall != null) stall.settle(server);
            LeviathanRig.sound(server, position(), LeviathanRig.S_DEATH, 5.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.sapper_leviathan.defeated"), false);
        }
    }

    /** Taken away without a kill (an operator's discard): the hangar is given back as it was built. */
    @Override
    public void remove(RemovalReason reason) {
        if (stall != null && reason.shouldDestroy() && isAlive() && level() instanceof ServerLevel server) stall.settle(server);
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return LeviathanRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!LeviathanRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its body runs 48 blocks behind the collar and its chain 26 more. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(50.0, 8.0, 50.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        chain.save(tag);
        muster.save(tag);
        if (stall != null) stall.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        chain.load(tag);
        muster.load(tag);
        stall = LeviathanStall.load(tag, level());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        LeviathanRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** S3 The Engine Wakes plays first: dust off the hangar roof, its lamps coming on, its eye lighting (#1257). */
    @Override
    protected net.minecraft.resources.ResourceLocation preludeScene() {
        return com.cybersicilian.exile_frontier.boss.BossScenes.ENGINE_WAKES;
    }
}
