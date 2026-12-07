package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Act;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Gape;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * The Ooze Regent (docs/bosses/02-ooze-regent.md): Act 1's side boss, a three-tiered drop of island gel with a crystal
 * crown and a nucleus you can see through it. Its verb is <b>go inside</b> ({@link OozeInside}): from outside the gel
 * turns every blow to a quarter, so the group learns its rhythm ({@link OozeCycle}), walks in through the open face and
 * strikes the nucleus before the Clench throws them out. At half health it drinks itself into the island
 * ({@link OozeDrink}) and comes up with two faces open.
 *
 * <p>Slice 2 (#2579): a Sounding Weight lowered into a slime island's pool raises it there ({@link SoundingWeightItem},
 * {@link #sound}), its arena sized from the island; the spawn egg still raises it anywhere, the arena's centre where it
 * rose. It Spits and Sprays its own globs ({@link GelGlobProjectile}), pops gel corks that seat on its open faces
 * ({@link OozeCorks}), and leaves puddles of film ({@link GelFilm}). Still to come: Dissonant's third phase (the Pulse
 * rides the film), the Drink's terrain, softening placed blocks, and its own sounds.
 */
public class OozeRegentEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/ooze_regent";
    static final float DRINK_AT = 0.5F;
    /** The pool's rim (its hops stay inside it), its leash, how far players count, and the Hollow seal. */
    static final double RIM = 14.0, LEASH = 20.0, PRESENT = 24.0, SEAL = 16.0;
    static final int RESET = 200;
    /** After a reset, empty ticks until a weight-raised Regent is gone and leaves its weight at the pool's edge. */
    static final int GONE = 600;
    /** The Sounding Weight's line pays out, goes taut and tugs twice; then the pool heaves (ticks). */
    static final int LINE = 60, HEAVE = 40;
    /** The arena's radius from a weight is the island's top less 2, within these (the leash stays rim + 4). */
    static final double RIM_LEAST = 12.0, RIM_MOST = LEASH - 4.0;

    /** Its skin: the sky islands' gel or the earth islands' (the same UVs, {@code ooze_regent_earth}). */
    public enum Variant {
        SKY, EARTH;

        public static Variant of(int ordinal) {
            return ordinal == EARTH.ordinal() ? EARTH : SKY;
        }
    }

    private static final EntityDataAccessor<Float> AIM =
            SynchedEntityData.defineId(OozeRegentEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BENEATH =
            SynchedEntityData.defineId(OozeRegentEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> VARIANT =
            SynchedEntityData.defineId(OozeRegentEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final OozeInside inside = new OozeInside(this);
    private final OozeCycle cycle = new OozeCycle(this);
    private final OozeDrink drink = new OozeDrink(this);
    private final GelFilm film = new GelFilm(this);
    private final OozeCorks corks = new OozeCorks(this);
    private double rim = RIM;
    /** Ticks left of the weight's sounding before it rises (0: risen); whether a weight raised it. */
    private int sounding, gone;
    private boolean weighed;
    private @Nullable Leap hop;
    private int hopTick, hopIn = -1, shadowFor, empty;
    private @Nullable Player shadowOf;
    private double shadowRadius;
    private boolean woke, testing, still;

    public OozeRegentEntity(EntityType<? extends OozeRegentEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /**
     * Act 1's side boss, below the Tolling Ring's 1000 by the yardstick (README § Boss health), solo base. Its attack
     * damage is the Settle's landing, a quarter of an on-band player at level 10.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return OozeRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, 0.0F);
        builder.define(BENEATH, false);
        builder.define(VARIANT, (byte) 0);
    }

    // ---- what its parts ask ----

    OozeInside inside() {
        return inside;
    }

    OozeCycle cycle() {
        return cycle;
    }

    GelFilm film() {
        return film;
    }

    OozeCorks corks() {
        return corks;
    }

    /** The arena's radius: its hops and the film's cap are measured inside it. */
    double rim() {
        return rim;
    }

    public Variant variant() {
        return Variant.of(entityData.get(VARIANT));
    }

    /** Its share {@code weight} of the Settle's blow (25% of an on-band player): the damage every attack scales. */
    float blow(float weight) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

    /**
     * Raised by a Sounding Weight from the pool at {@code centre}: its arena that pool's island, {@code rim} out (held to
     * {@link #RIM_LEAST}-{@link #RIM_MOST}), its skin the island's. It waits hidden under the pool while the line pays
     * out and the pool heaves ({@link #LINE} + {@link #HEAVE} ticks), then rises.
     */
    public void sound(BlockPos centre, double rim, Variant variant) {
        arena.setCentre(centre);
        this.rim = Mth.clamp(rim, RIM_LEAST, RIM_MOST);
        entityData.set(VARIANT, (byte) variant.ordinal());
        weighed = true;
        sounding = LINE + HEAVE;
        setBeneath(true);
    }

    /** The aim bone's yaw (degrees, world): where its pseudopods reach, apart from the quarter its body faces. */
    public float aim() {
        return entityData.get(AIM);
    }

    /** Gone under the island in the Drink: hidden, untouchable. */
    public boolean beneath() {
        return entityData.get(BENEATH);
    }

    void setBeneath(boolean under) {
        entityData.set(BENEATH, under);
        setInvisible(under);
    }

    boolean alive() {
        return isAlive() && !drink.running();
    }

    /** True while it is in a hop's arc (the cycle holds its beats). */
    boolean flying() {
        return hop != null || hopIn >= 0 || drink.running();
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    /** {@code at}, pulled in to {@code margin} inside the rim, at its own height. */
    Vec3 inArena(Vec3 at, double margin) {
        Vec3 c = centre();
        Vec3 off = new Vec3(at.x - c.x, 0.0, at.z - c.z);
        double max = Math.max(0.0, rim - margin);
        if (off.length() > max) off = off.normalize().scale(max);
        return new Vec3(c.x + off.x, getY(), c.z + off.z);
    }

    /** Turns its body the quarter that brings its front nearest {@code at}; it never turns between quarters. */
    void faceQuarter(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Math.round(want / 90.0F) * 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        aimAt(at);
    }

    void aimAt(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        entityData.set(AIM, (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F);
    }

    void gape(Gape gape) {
        level().broadcastEntityEvent(this, gape.event);
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    void windUp(int ticks, Runnable land) {
        windup(ticks, land);
    }

    /** A hop along {@code leap}, leaving the ground {@code delay} ticks from now (its crouch is the clip's). */
    void hopTo(Leap leap, int delay) {
        hop = leap;
        hopTick = 0;
        hopIn = Math.max(0, delay);
    }

    /** The Sky Slam's shadow rides on {@code target} for {@code ticks}, then locks (the cycle's windup takes over). */
    void followShadow(Player target, int ticks, double radius) {
        shadowOf = target;
        shadowFor = ticks;
        shadowRadius = radius;
    }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow on {@code victim}: its share of the Settle's damage, and a throw along {@code away}. True when it landed. */
    boolean strike(LivingEntity victim, float weight, Vec3 away, double strength) {
        if (!victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    /** GameTests: raises it with no one near, so its faces can be opened and clenched by hand. */
    void wakeForTest() {
        woke = true;
        testing = true; // nobody near is no reason to reset
    }

    /** GameTests: it keeps its cycle still (no gapes, blows, corks or globs of its own), so a test drives it by hand. */
    void stillForTest() {
        still = true;
    }

    boolean drinking() {
        return drink.running();
    }

    // ---- its fight ----

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return beneath() || sounding > 0 || super.isInvulnerableTo(source);
    }

    /** The nucleus is reached only from inside: a blow from outside meets the gel first, and the nucleus refuses it. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        if (part instanceof BossPartEntity<?> box && OozeRig.NUCLEUS.equals(box.bone())
                && !inside.holds(source.getEntity())) {
            return false;
        }
        return super.hurtPart(part, source, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (arena.centre().equals(BlockPos.ZERO)) arena.setCentre(blockPosition()); // where it rose
        film.tick(level);
        if (sounding > 0) {
            tickSounding(level);
            return;
        }
        if (!woke) {
            if (players(PRESENT).isEmpty()) {
                if (weighed && ++gone >= GONE) leaveWeight(level);
                return;
            }
            gone = 0;
            reveal();
            woke = true;
        }
        if (revealing()) return;
        if (resetIfEmpty(level)) return;
        tickHop();
        tickShadow(level);
        if (drink.running()) {
            drink.tick(level);
            return;
        }
        inside.tick(level);
        if (!windingUp() && phase() < 2 && getHealth() / getMaxHealth() <= DRINK_AT) {
            setPhase(2);
            return;
        }
        if (!still) cycle.tick(level);
        if (tickCount % 20 == 0 && !windingUp()) {
            arena.pullHome(this);
        }
    }

    /** The weight's line pays out (a creak every 10 ticks), tugs twice, then the pool heaves; at the end it rises. */
    private void tickSounding(ServerLevel level) {
        int t = LINE + HEAVE - sounding--;
        Vec3 c = centre();
        if (t < LINE && t % 10 == 0) OozeRig.sound(level, c, "line", 1.0F, 0.8F + t / 200.0F);
        if (t == LINE - 10 || t == LINE) {
            OozeRig.sound(level, c, "tug", 1.4F, 0.7F);
            level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), c.x, c.y + 0.2, c.z, 12, 0.6, 0.1, 0.6, 0.08);
        }
        if (t >= LINE) {
            if (t % 8 == 0) OozeRig.sound(level, c, "gurgle", 1.6F, 0.6F);
            level.sendParticles(OozeRig.fx(OozeRig.P_BUBBLE), c.x, c.y + 0.1, c.z, 4, 2.5, 0.1, 2.5, 0.02);
        }
        if (sounding == 0) setBeneath(false); // it rises: the reveal (the summon clip) runs once a player is near
    }

    /** Nobody came back: it sinks for good, and the weight lies at the pool's edge, so a wipe never costs the summon. */
    private void leaveWeight(ServerLevel level) {
        Vec3 edge = centre().add(4.0, 0.5, 0.0);
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, edge.x, edge.y, edge.z,
                new net.minecraft.world.item.ItemStack(OozeRegistry.SOUNDING_WEIGHT.get())));
        film.clear(level);
        corks.dissolve(level);
        discard();
    }

    private void tickHop() {
        if (hop == null) return;
        if (hopIn > 0) {
            hopIn--;
            return;
        }
        hopIn = -1;
        hop.carry(this, ++hopTick);
        if (hopTick >= hop.ticks()) {
            Leap.release(this);
            hop = null;
        }
    }

    private void tickShadow(ServerLevel level) {
        if (shadowOf == null) return;
        if (--shadowFor < 0 || !shadowOf.isAlive()) {
            shadowOf = null;
            return;
        }
        aimAt(shadowOf.position());
        new GroundMark(shadowOf.position(), shadowRadius, OozeRig.SHADOW).draw(level, 0.3);
    }

    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        BossImpact.shake(level, position(), 30.0, 0.5F, 16);
        if (to == 2) {
            director().clear();
            drink.start(level);
        }
    }

    private boolean resetIfEmpty(ServerLevel level) {
        empty = players(PRESENT).isEmpty() && !testing ? empty + 1 : 0;
        if (empty < RESET) return false;
        empty = 0;
        inside.release(level);
        film.clear(level);
        corks.dissolve(level);
        director().clear();
        if (hop != null) Leap.release(this);
        hop = null;
        hopIn = -1;
        setBeneath(false);
        setHealth(getMaxHealth());
        setPhase(1);
        cycle.restart();
        Vec3 c = centre();
        setPos(c.x, c.y, c.z);
        woke = false;
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(OozeRig.fx(OozeRig.P_SPARK), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.1);
            reel(10);
        }
    }

    /** The rise: the still pool bulges, a dome of gel climbs out of it and stacks into three tiers under its crown. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (level() instanceof ServerLevel level) OozeRig.sound(level, position(), "rise", 2.5F, 0.6F);
        if (ticks < OozeRig.SUMMON_TICKS) windup(OozeRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            inside.release(server);
            film.clear(server);
            corks.pacify();
            OozeRig.sound(server, position(), "death", 3.0F, 0.5F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.ooze_regent.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            inside.release(server);
            film.clear(server);
            if (!isDeadOrDying()) corks.dissolve(server);
        }
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return OozeRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!OozeRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.0, 4.0, 3.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        cycle.save(tag);
        film.save(tag);
        tag.putBoolean("Woke", woke);
        tag.putDouble("Rim", rim);
        tag.putByte("Variant", entityData.get(VARIANT));
        tag.putBoolean("Weighed", weighed);
        tag.putInt("Sounding", sounding);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        cycle.load(tag);
        film.load(tag);
        woke = tag.getBoolean("Woke");
        if (tag.contains("Rim")) rim = Mth.clamp(tag.getDouble("Rim"), RIM_LEAST, RIM_MOST);
        entityData.set(VARIANT, tag.getByte("Variant"));
        weighed = tag.getBoolean("Weighed");
        sounding = tag.getInt("Sounding");
        Leap.release(this); // a hop or a Drink is not saved: it stands where it was
        setBeneath(sounding > 0);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        OozeRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
