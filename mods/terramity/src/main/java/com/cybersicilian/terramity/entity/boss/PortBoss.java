package com.cybersicilian.terramity.entity.boss;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.util.Delayed;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * What Terramity's bosses share, written once: the boss bar, the "busy" lock a move holds (upstream's hidden
 * {@code entity_attacking} effect: rooted, no melee, no new move), moves started as GeckoLib triggered animations and
 * timed with {@link Delayed}, a long death with its own clip, fall immunity, and the poof when a player dies near it.
 * <p>
 * Pack rules over upstream's: no vanilla XP (#1500's rule 8), no multiplayer health scaling here (the pack scales
 * bosses itself), and the despawn takes the boss, not whoever landed the killing blow (upstream bug).
 */
@EventBusSubscriber(modid = Terramity.MOD_ID)
public abstract class PortBoss extends Monster implements GeoEntity {
    private static final AttributeModifier ROOTED =
            new AttributeModifier(Terramity.id("boss_rooted"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    /** A player dying this close to a boss sends it away, as upstream's BOSS_DESPAWN. */
    public static final double DESPAWN_RADIUS = 24;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Null for a minion that fights like a boss but shows no bar (the dungeon effigy). */
    @Nullable
    private final ServerBossEvent bar;
    private final MobAnims anims;
    private final int deathTicks;
    private long busyUntil;

    protected PortBoss(EntityType<? extends PortBoss> type, Level level, @Nullable BossEvent.BossBarColor colour,
                       BossEvent.BossBarOverlay overlay, MobAnims anims, int deathTicks) {
        super(type, level);
        this.bar = colour == null ? null : new ServerBossEvent(getDisplayName(), colour, overlay);
        this.anims = anims;
        this.deathTicks = deathTicks;
        this.xpReward = 0;
        this.noCulling = true;
        setPersistenceRequired();
    }

    // ---- the busy lock

    /** Holds the boss in place for {@code ticks}: no walking, no melee, no new move. */
    protected void busyFor(int ticks) {
        busyUntil = Math.max(busyUntil, level().getGameTime() + ticks);
        getNavigation().stop();
    }

    public boolean busy() {
        return level().getGameTime() < busyUntil;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            if (busy() && !speed.hasModifier(ROOTED.id())) speed.addTransientModifier(ROOTED);
            else if (!busy() && speed.hasModifier(ROOTED.id())) speed.removeModifier(ROOTED.id());
        }
        if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
    }

    // ---- moves

    /** Starts a move's clip on every watching client. */
    protected void play(String move) {
        triggerAnim(MobAnims.PROCEDURE, move);
    }

    /** Runs part of a move {@code ticks} from now, only if the boss is still alive and in the world then. */
    protected void after(int ticks, Runnable work) {
        Delayed.after(ticks, () -> isAlive() && !isRemoved(), work);
    }

    protected ServerLevel server() {
        return (ServerLevel) level();
    }

    /** Every living thing but this boss (and its own kind, when {@code sparesKin}) in a box around {@code centre}. */
    protected List<LivingEntity> around(Vec3 centre, double radius, boolean sparesKin) {
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius),
                e -> e != this && e.isAlive() && !(sparesKin && e.getClass() == getClass()));
    }

    protected List<Player> playersAround(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius), p -> !p.isSpectator());
    }

    protected void sound(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    protected void particles(ParticleOptions type, Vec3 at, int count, double spread, double speed) {
        server().sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    /** Where the eye's line of sight meets a block within {@code reach}, or the far end when nothing is hit. */
    protected Vec3 aimPoint(double reach) {
        Vec3 eye = getEyePosition();
        Vec3 end = eye.add(getLookAngle().scale(reach));
        var hit = level().clip(new net.minecraft.world.level.ClipContext(eye, end,
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        return hit.getLocation();
    }

    // ---- boss bar, immunity, death

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bar != null) bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bar != null) bar.removePlayer(player);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !immuneTo(source) && super.hurt(source, amount);
    }

    /** Damage this fighter ignores; every one ignores falls and drowning, subclasses add their own. */
    protected boolean immuneTo(DamageSource source) {
        return source.is(DamageTypes.FALL) || source.is(DamageTypeTags.IS_DROWNING);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= deathTicks && !level().isClientSide && !isRemoved()) {
            deathDone(position());
            remove(RemovalReason.KILLED);
        }
    }

    /** The end of the death clip, just before the body is removed; most bosses leave as they despawn. */
    protected void deathDone(Vec3 at) {
        vanish(at);
    }

    /** Bosses leave when a player dies near them; minions stay. */
    protected boolean leavesOnPlayerDeath() {
        return bar != null;
    }

    /** The boss leaves in a cloud: its death, and its despawn when a player falls near it. */
    protected void vanish(Vec3 at) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 90, 1, 1, 1, 0.2);
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.NEUTRAL, 2F, 1F);
        }
    }

    /** The spire's dead go in soul fire and souls with their own sound (upstream's shared Duskrok death). */
    protected void vanishAs(Vec3 at, SoundEvent sound) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 75, 1, 1, 1, 0.1);
            sl.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 75, 1, 1, 1, 0.1);
            sl.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1F, 1F);
        }
    }

    /** A boss's name card on every player's screen within {@code radius} (upstream ran /title for it). */
    public static void announce(ServerLevel level, Vec3 at, double radius, Component title, @Nullable Component subtitle) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(at, at).inflate(radius))) {
            if (subtitle != null) p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }

    @SubscribeEvent
    static void playerDied(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Vec3 at = player.position();
        for (PortBoss boss : player.level().getEntitiesOfClass(PortBoss.class, player.getBoundingBox().inflate(DESPAWN_RADIUS),
                PortBoss::leavesOnPlayerDeath)) {
            Delayed.after(20, () -> boss.isAlive() && !boss.isRemoved() && player.getHealth() <= 0, () -> {
                boss.vanish(at);
                boss.discard();
            });
        }
    }

    // ---- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        anims.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Lets a delayed part of a move check that its target is still worth hitting. */
    protected static boolean alive(Entity e) {
        return e != null && e.isAlive() && !e.isRemoved();
    }
}
