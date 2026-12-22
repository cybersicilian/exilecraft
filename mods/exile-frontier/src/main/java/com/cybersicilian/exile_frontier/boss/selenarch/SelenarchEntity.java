package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Heft;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchRig.Act;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Selenarch, Weightless Juggernaut (docs/bosses/26-selenarch.md): Act 9's closing boss on the Moon, a colossal
 * lunar ram in anorthosite plates. Its verb is the group's: <b>drive it over the edge</b>. Braced, it takes a fifth of
 * any push; light (in the air, or in the skid at a charge's end) it takes all of it ({@link Heft}). A fall of
 * {@link SelenarchFall#DROP} blocks or more breaks a plate and deals the fall's damage, and then it makes the Return.
 *
 * <p>Phases: the Count (to {@link #FIRST_RING}), the Wane (to {@link #PERIGEE}), Perigee; in Dissonant a fourth,
 * Zenith, at {@link #ZENITH}. Attacks in {@link SelenarchAttacks}, charges in {@link SelenarchCharge}, falls and the
 * Return in {@link SelenarchFall}; its rig, parts and clips in {@link SelenarchRig}. Its finisher, Hoof-Pinned
 * ({@link SelenarchFinisher}), is freed by any push that moves it.
 *
 * <p>Its ground is the Shelf ({@link SelenarchShelf}, #2425): the arena's centre is the tether stone, the Terminator
 * lies across it from the Wane ({@link SelenarchTerminator}), Perigee climbs its dome ({@link SelenarchPerigee}), and
 * its rules on fight blocks and pillars are {@link SelenarchGuard}'s. An Air Lure opened away from a Shelf still calls
 * it (slice 1): the centre is where the lure was opened, and the Shelf's set pieces are left out.
 */
public class SelenarchEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/selenarch";
    /** Health shares where its phases begin: the First Ring, Perigee, and Dissonant's Zenith. */
    static final float FIRST_RING = 0.65F, PERIGEE = 0.30F, ZENITH = 0.15F;
    /** The leash (3D: the crater floor under the Lip counts as home), the Hollow seal, and the Shelf's reach. */
    static final double LEASH = 56.0, SEAL = 30.0, SHELF = 26.0;
    /** Ticks with no player on the Shelf or in the crater before it goes back down to its star. */
    static final int RESET = 300;
    /** How far players count as on the Shelf or in the crater. */
    static final double PRESENT = 64.0;
    /** A crouching player's suit boots grip: knockback taken this much. */
    static final double CLAMP = 0.5;
    /** Ticks its death clip plays (the rings going out one by one). */
    static final int DEATH_TICKS = 100;
    /** Turning toward its target between blows, degrees a tick. */
    private static final float TURN = 6.0F;
    private static final double APPROACH = 22.0;

    /** What its body is doing, for the client's loop. */
    public enum Stance { BRACED, CHARGING, AIRBORNE, FALLING }

    /** Its blows, each its own damage type ({@code exile_frontier:selenarch_<name>}), for the death message. */
    enum Blow {
        CHARGE, BOUND, HOOK, TOSS, RING, SHED;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("selenarch_" + name().toLowerCase(Locale.ROOT)));
    }

    private static final EntityDataAccessor<Byte> STANCE =
            SynchedEntityData.defineId(SelenarchEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final Heft heft = new Heft(this, this::flying);
    private final SelenarchFall fall = new SelenarchFall(this);
    private final SelenarchCharge charge = new SelenarchCharge(this);
    private final SelenarchAttacks attacks = new SelenarchAttacks(this);
    private final SelenarchShelf shelf = new SelenarchShelf(this);
    private final SelenarchGuard guard = new SelenarchGuard(this);
    private final SelenarchTerminator terminator = new SelenarchTerminator(this);
    private final SelenarchPerigee perigee = new SelenarchPerigee(this);
    /** A scripted leap in flight, how far through, the drift pushes have given it, and what its landing does. */
    private @Nullable Leap flight;
    private int flightAt;
    private Vec3 drift = Vec3.ZERO, driftSpeed = Vec3.ZERO;
    private @Nullable Runnable landed;
    private int empty;

    public SelenarchEntity(EntityType<? extends SelenarchEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /**
     * Act 9's closer, level 84: more than Vohr Ym Terat's 4100, inside Act 9's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06), before party scaling. Its attack damage is the
     * Charge's blow, the unit its other attacks are weighed in. Knockback resistance is 0: {@link Heft} sets it.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return SelenarchRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, (byte) Stance.BRACED.ordinal());
    }

    // ---- what its parts ask ----

    public Heft heft() {
        return heft;
    }

    SelenarchFall fall() {
        return fall;
    }

    SelenarchCharge charge() {
        return charge;
    }

    SelenarchAttacks attacks() {
        return attacks;
    }

    BossArena arena() {
        return arena;
    }

    SelenarchShelf shelf() {
        return shelf;
    }

    SelenarchGuard guard() {
        return guard;
    }

    SelenarchTerminator terminator() {
        return terminator;
    }

    /** Client and server: its stance, for the loop its model plays. */
    public Stance stance() {
        return Stance.values()[Mth.clamp(entityData.get(STANCE), 0, Stance.values().length - 1)];
    }

    /** The horn rings lit: one per phase reached (the glow layer reads it). */
    public int ringsLit() {
        return phase();
    }

    /**
     * Sets the fight's centre: a Shelf's tether stone (the fight binds to that Shelf, and Hollow's seal stands round the
     * whole crater) or, away from any Shelf, where the Air Lure was opened.
     */
    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
        if (shelf.bind(level(), centre)) seal.setRadius(SelenarchShelf.CRATER_R + 2.0);
    }

    /** A Zenith Return: the first broken plate grows back. */
    void regrowPlate() {
        for (String plate : SelenarchRig.PLATES) {
            if (parts().broken(plate)) {
                parts().mend(plate);
                return;
            }
        }
    }

    /** Plates broken so far. */
    public int platesBroken() {
        int n = 0;
        for (String plate : SelenarchRig.PLATES) if (parts().broken(plate)) n++;
        return n;
    }

    /** In the air on a scripted leap (its ground flag is stale meanwhile). */
    boolean flying() {
        return flight != null;
    }

    /** Busy: winding a blow, mid-charge, in the air, or down after a fall. */
    boolean busy() {
        return windingUp() || charge.running() || flight != null || fall.down();
    }

    /** True when ground lies under its feet. */
    boolean grounded() {
        return !level().noCollision(this, getBoundingBox().move(0.0, -0.6, 0.0));
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** Players in the fight within {@code radius} (and 12 blocks up or down: the ram is tall). */
    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 12.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** Fighting one player alone: its skid lasts longer. */
    boolean solo() {
        return players(PRESENT).size() <= 1;
    }

    float damage(float weight) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

    /**
     * A blow on {@code victim}: its share of the Charge's damage, and a throw along {@code away} of {@code strength}
     * (halved for a crouching player: the suit's boots clamp). True when it landed.
     */
    boolean strike(LivingEntity victim, Blow blow, float weight, Vec3 away, double strength) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, damage(weight))) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(victim.isCrouching() ? strength * CLAMP : strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    /** The ground under {@code at} (the highest surface), at its column. */
    Vec3 ground(Vec3 at) {
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        return new Vec3(at.x, y, at.z);
    }

    /** The Shelf's centre on the ground, or where it stands when it has none. */
    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    /**
     * A spot on the Shelf for a leap at {@code want}: pulled in to {@code margin} inside the Shelf's reach, and to the
     * centre when it lies far off the Shelf's level (a player down in the crater).
     */
    Vec3 shelfSpot(@Nullable Vec3 want, double margin) {
        Vec3 c = centre();
        Vec3 at = want == null || Math.abs(want.y - c.y) > 6.0 ? c : want;
        Vec3 off = new Vec3(at.x - c.x, 0.0, at.z - c.z);
        double reach = Math.max(0.0, SHELF - margin);
        if (off.length() > reach) at = c.add(off.normalize().scale(reach));
        return ground(at);
    }

    /**
     * Flies {@code leap}: carried along its curve, drifting as pushes reach it (light in the air: a blast in mid-arc
     * carries it), then {@code onLand} once down. A fall counts from where it meant to land.
     */
    void fly(Leap leap, Runnable onLand) {
        flight = leap;
        flightAt = 0;
        drift = Vec3.ZERO;
        driftSpeed = Vec3.ZERO;
        landed = onLand;
        fall.planned(leap.to());
    }

    private void tickFlight() {
        if (flight == null) return;
        Vec3 pushed = getDeltaMovement(); // what pushes gave it since the last carry
        driftSpeed = driftSpeed.scale(0.91).add(pushed.x, 0.0, pushed.z);
        drift = drift.add(driftSpeed);
        flight.carry(this, ++flightAt);
        if (drift.lengthSqr() > 1.0E-6) setPos(position().add(drift));
        if (flightAt >= flight.ticks()) {
            Leap.release(this);
            setOnGround(grounded()); // its ground flag went stale on the curve
            flight = null;
            Runnable then = landed;
            landed = null;
            if (then != null) then.run();
        }
    }

    // ---- pushes (Heft): every source through its share ----

    @Override
    public void knockback(double strength, double x, double z) {
        heft.sync();
        super.knockback(strength, x, z);
        moved(getLastHurtByMob(), strength * heft.share());
    }

    @Override
    public void push(double x, double y, double z) {
        Vec3 v = heft.scale(new Vec3(x, y, z));
        super.push(v.x, v.y, v.z);
        moved(null, v.horizontalDistance());
    }

    /** Players and mobs don't shove a nine-block ram by walking into it. */
    @Override
    public boolean isPushable() {
        return false;
    }

    private void moved(@Nullable Entity by, double felt) {
        if (heft.pushed(by, felt)) finisher().free();
    }

    /** Vanilla's fall damage never applies: {@link SelenarchFall} deals a long fall's damage itself. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.is(DamageTypeTags.IS_EXPLOSION)) heft.sync(); // its blast push follows
        boolean hit = super.hurt(source, amount);
        if (hit && source.is(DamageTypeTags.IS_EXPLOSION)) moved(source.getEntity(), heft.share());
        return hit;
    }

    // ---- its fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (finisher().busy()) heft.lightFor(1); // rearing over a spent player is light
        heft.sync();
        tickFlight();
        fall.tick(level);
        charge.tick(level);
        attacks.tickHazards(level);
        guard.tick(level);
        terminator.tick(level);
        shelf.slide(level);
        if (heft.light() && horizontalCollision) guard.smash(level, getBoundingBox().inflate(0.6, 0.0, 0.6));
        entityData.set(STANCE, (byte) stanceNow().ordinal());
        if (resetIfEmpty()) return;
        if (fall.down() || flight != null) return;
        if (!busy()) phases(level);
        if (arena.pullHome(this)) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && !busy()) approach(target);
        attacks.tick(level);
    }

    private Stance stanceNow() {
        if (flight != null) return Stance.AIRBORNE;
        if (charge.galloping()) return Stance.CHARGING;
        return fall.falling() ? Stance.FALLING : Stance.BRACED;
    }

    /** Between blows it turns to its target, head low, and closes on a far one at a slow gallop. */
    private void approach(LivingEntity target) {
        Vec3 shade = terminator.shade(position()); // from the Wane it fights from the shadow side
        if (shade != null && tickCount % 10 == 0) {
            getNavigation().moveTo(shade.x, shade.y, shade.z, 0.9);
            return;
        }
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (distanceTo(target) <= APPROACH) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.9); // a path a half second, not every tick
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= FIRST_RING) setPhase(2);
        else if (phase() < 3 && share <= PERIGEE) setPhase(3);
        else if (phase() < 4 && share <= ZENITH && Resonance.dissonant(level.getServer())) setPhase(4);
    }

    /** No player on the Shelf or in the crater for {@link #RESET} ticks: it goes back down to its star. */
    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        end((ServerLevel) level());
        discard();
        return true;
    }

    /** Each phase's beat: a horn ring lights; the First Ring, Perigee's leap (the left horn snaps), Zenith's roar. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        charge.stop();
        Vec3 horns = position().add(0.0, getBbHeight(), 0.0);
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_RING), horns.x, horns.y, horns.z, 40, 1.5, 0.8, 1.5, 0.05);
        SelenarchRig.sound(level, position(), SelenarchRig.S_RING, 4.0F, 0.8F + 0.1F * to);
        BossImpact.shake(level, position(), 40.0, 0.6F, 24);
        switch (to) {
            case 2 -> {
                attacks.firstRing(level);
                terminator.start();
            }
            case 3 -> {
                parts().shatter(SelenarchRig.HORN_L, false);
                perigee.start(level);
            }
            default -> reel(30);
        }
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(SelenarchRig.fx(SelenarchRig.P_REGOLITH), at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.1);
        if (zone.equals(SelenarchRig.HORN_L)) {
            level.sendParticles(SelenarchRig.fx(SelenarchRig.P_RING), at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.1);
        }
    }

    /** The reveal: it climbs out of the crater, horns first, held still for the rise clip's whole length. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.RISE);
        if (level() instanceof ServerLevel level) SelenarchRig.sound(level, position(), SelenarchRig.S_RISE, 4.0F, 1.0F);
        if (ticks < SelenarchRig.RISE_TICKS) windup(SelenarchRig.RISE_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.RISE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (flight != null) Leap.release(this);
        flight = null;
        charge.stop();
        if (level() instanceof ServerLevel server) {
            end(server);
            SelenarchRig.sound(server, position(), SelenarchRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.selenarch.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) end(server);
        super.remove(reason);
    }

    /** The fight is over (a win, a reset, a discard): its hazards go, fight blocks crumble, the Shelf is put back. */
    private void end(ServerLevel level) {
        attacks.clear(level);
        guard.end(level);
        terminator.stop();
        shelf.restore(level);
    }

    @Override
    protected int deathTicks() {
        return DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!SelenarchRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its horns stand twelve blocks up and it is fifteen long. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(6.0, 3.0, 6.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        fall.save(tag);
        attacks.save(tag);
        shelf.save(tag);
        guard.save(tag);
        terminator.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        fall.load(tag);
        attacks.load(tag);
        shelf.load(tag, level());
        guard.load(tag);
        terminator.load(tag);
        setNoGravity(false); // a leap is not saved: it lands on load
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        SelenarchRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.selenarch(this);
    }
}
