package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale Orrery, the rung 5 sky boss (#181): a drifting brass orrery of the old artificer order, built to read the
 * stars before they fell, now spinning wild in storms. It is called with a Storm Lens on a lightning rod above a
 * mountain peak in a thunderstorm ({@link StormLensItem}).
 *
 * <p>Phase one: it orbits high over its target and its rings sweep gusts. A gust is telegraphed a second early (a
 * stream of wind through everyone in reach, showing which way it will blow); when it lands it shoves everyone hard
 * sideways, meant to throw people off the peak. Crouching on the ground braces against most of it. Phase two (half
 * health): two planets break into orbit around it, and it takes a fifth of the damage until both are knocked out.
 * It passes through walls, and when the thunderstorm ends it flees and is gone. Its death sets the
 * {@code boss/gale_orrery} world flag.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: it calls lightning down on
 * players, each strike marked by sparks on the ground a moment before it lands. In a Hollow world it punishes the
 * brace: anyone who stays still on the ground for three seconds gets a gust aimed straight at them.
 */
public class GaleOrreryEntity extends Monster {
    public static final String FLAG = "boss/gale_orrery";
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(GaleOrreryEntity.class, EntityDataSerializers.INT);
    private static final int TELEGRAPH_TICKS = 20;
    private static final int STRIKE_TELEGRAPH_TICKS = 30;
    /** Hollow: ticks a player may stand still on the ground before a gust is aimed at them. */
    private static final int STILL_TICKS = 60;
    private static final int AIMED_TELEGRAPH_TICKS = 15;

    /** Hollow seals the fight in (#183). */
    private final ArenaSeal seal = new ArenaSeal(32.0);
    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true);
    private int gustTimer;
    private int fadeTicks;
    /** The horizontal direction the next sweeping gust blows, chosen when its telegraph starts. */
    private Vec3 gustDir = new Vec3(1, 0, 0);
    private int strikeTimer;
    private final List<Strike> strikes = new ArrayList<>();
    /** Hollow: how long each player has stood still on the ground, and where. */
    private final Map<UUID, Integer> stillFor = new HashMap<>();
    private final Map<UUID, Vec3> lastSeenAt = new HashMap<>();
    /** Hollow: gusts aimed at one player, ticks until each lands. */
    private final Map<UUID, Integer> aimed = new HashMap<>();

    /** A telegraphed lightning strike: where it lands and how long until it does. */
    private static final class Strike {
        final BlockPos pos;
        int ticks;

        Strike(BlockPos pos, int ticks) {
            this.pos = pos;
            this.ticks = ticks;
        }
    }

    public GaleOrreryEntity(EntityType<? extends GaleOrreryEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0; // No vanilla XP in this pack; Exile Core grants character XP on boss kills.
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 480.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 80.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        seal.tick(this, Resonance.hollow(level().getServer()));
        ServerLevel level = (ServerLevel) level();

        if (!Sky.thunderingAt(level, blockPosition())) {
            // The storm has passed: it climbs away on the last of the wind, to be called again in another storm.
            setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.08, 0));
            if (++fadeTicks > 100) {
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 60, 2, 1, 2, 0.05);
                level.getServer().getPlayerList().broadcastSystemMessage(
                        Component.translatable("exile_frontier.boss.gale_orrery.fled"), false);
                discard();
            }
            return;
        }
        fadeTicks = 0;

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }

        double angle = tickCount * Math.PI / 120.0; // once around every 240 ticks
        double radius = phase() == 1 ? 12.0 : 10.0;
        double height = phase() == 1 ? 11.0 : 8.0;
        Vec3 goal = target.position().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        Vec3 toGoal = goal.subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.7)
                .add(toGoal.normalize().scale(Math.min(0.4, toGoal.length() * 0.1))));
        getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            entityData.set(PHASE, 2);
            playSound(SoundEvents.BEACON_ACTIVATE, 4.0F, 0.6F);
            spawnPlanets(level, target, 2);
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            entityData.set(PHASE, 3);
            playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5.0F, 0.6F);
        }

        int period = switch (phase()) {
            case 1 -> 80;
            case 2 -> 70;
            default -> 60;
        };
        gustTimer++;
        if (gustTimer == period - TELEGRAPH_TICKS) {
            double a = random.nextDouble() * Math.PI * 2.0;
            gustDir = new Vec3(Math.cos(a), 0, Math.sin(a));
            playSound(SoundEvents.ELYTRA_FLYING, 3.0F, 1.4F);
        }
        if (gustTimer > period - TELEGRAPH_TICKS && gustTimer < period && gustTimer % 4 == 0) {
            telegraphGust(level);
        }
        if (gustTimer >= period) {
            gust(level);
            gustTimer = 0;
        }

        if (phase() >= 3) {
            lightning(level);
        }
        if (Resonance.hollow(level.getServer())) {
            punishStillness(level);
        }
    }

    private List<Player> playersInReach() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24.0, 32.0, 24.0),
                p -> !p.isCreative() && !p.isSpectator());
    }

    /** A stream of wind through each player along the coming gust's direction, so you can see which way to lean. */
    private void telegraphGust(ServerLevel level) {
        for (Player p : playersInReach()) {
            for (int i = -3; i <= 3; i++) {
                double x = p.getX() - gustDir.x * 4.0 + gustDir.z * i * 0.6;
                double z = p.getZ() - gustDir.z * 4.0 - gustDir.x * i * 0.6;
                // Count 0 makes the offsets a velocity, so the particles stream the way the gust will blow.
                level.sendParticles(ParticleTypes.CLOUD, x, p.getY() + 0.3 + (i & 1) * 0.6, z, 0,
                        gustDir.x, 0.0, gustDir.z, 0.5);
            }
        }
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 6, 1.5, 0.5, 1.5, 0.02);
    }

    /** The sweeping gust: shoves everyone in reach along {@link #gustDir}. */
    private void gust(ServerLevel level) {
        playSound(SoundEvents.PHANTOM_SWOOP, 5.0F, 0.5F);
        double strength = phase() == 1 ? 1.4 : 1.8;
        for (Player p : playersInReach()) {
            shove(level, p, gustDir, strength);
        }
    }

    /** Pushes one player along {@code dir}. Crouching on the ground braces against most of it. */
    private void shove(ServerLevel level, Player p, Vec3 dir, double strength) {
        double s = p.onGround() && p.isShiftKeyDown() ? strength * 0.3 : strength;
        p.setDeltaMovement(p.getDeltaMovement().add(dir.x * s, 0.35, dir.z * s));
        if (p instanceof ServerPlayer) {
            p.hurtMarked = true; // makes the server send the new motion to the player's client
        }
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1.0, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.5, p.getZ(), 0, dir.x, 0.1, dir.z, 0.8);
    }

    /** Dissonant: every so often, mark a spot under a player and bring lightning down on it a moment later. */
    private void lightning(ServerLevel level) {
        if (++strikeTimer >= 45) {
            strikeTimer = 0;
            List<Player> players = playersInReach();
            if (!players.isEmpty()) {
                Player p = players.get(random.nextInt(players.size()));
                strikes.add(new Strike(p.blockPosition(), STRIKE_TELEGRAPH_TICKS));
                level.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0F, 1.6F);
            }
        }
        for (Iterator<Strike> it = strikes.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            if (--s.ticks <= 0) {
                it.remove();
                // A real bolt, but only ever where a player was standing and only after the warning ring.
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(Vec3.atBottomCenterOf(s.pos));
                    level.addFreshEntity(bolt);
                }
            } else if (s.ticks % 3 == 0) {
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6.0;
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.pos.getX() + 0.5 + Math.cos(a) * 1.5,
                            s.pos.getY() + 0.1, s.pos.getZ() + 0.5 + Math.sin(a) * 1.5, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    /** Hollow: a player who braces still on the ground for three seconds gets a gust aimed straight at them. */
    private void punishStillness(ServerLevel level) {
        List<Player> players = playersInReach();
        for (Player p : players) {
            UUID id = p.getUUID();
            Vec3 last = lastSeenAt.put(id, p.position());
            boolean still = p.onGround() && last != null && last.distanceToSqr(p.position()) < 0.0025;
            int ticks = still ? stillFor.getOrDefault(id, 0) + 1 : 0;
            if (ticks >= STILL_TICKS && !aimed.containsKey(id)) {
                aimed.put(id, AIMED_TELEGRAPH_TICKS);
                playSound(SoundEvents.PHANTOM_FLAP, 3.0F, 0.6F);
                ticks = 0;
            }
            stillFor.put(id, ticks);
        }
        for (Iterator<Map.Entry<UUID, Integer>> it = aimed.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            Player p = players.stream().filter(q -> q.getUUID().equals(e.getKey())).findFirst().orElse(null);
            if (p == null) {
                it.remove();
                continue;
            }
            Vec3 at = p.position().subtract(position());
            Vec3 dir = new Vec3(at.x, 0, at.z);
            dir = dir.lengthSqr() < 1.0E-4 ? gustDir : dir.normalize();
            int left = e.getValue() - 1;
            if (left <= 0) {
                it.remove();
                // Aimed gusts ignore the brace: that is the point of them.
                p.setDeltaMovement(p.getDeltaMovement().add(dir.x * 2.0, 0.4, dir.z * 2.0));
                if (p instanceof ServerPlayer) {
                    p.hurtMarked = true;
                }
                playSound(SoundEvents.PHANTOM_SWOOP, 5.0F, 0.7F);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1.0, p.getZ(), 1, 0, 0, 0, 0);
            } else {
                e.setValue(left);
                // A line of wind from the Orrery down to the player it has picked out.
                for (int i = 0; i < 8; i++) {
                    Vec3 point = position().add(p.position().subtract(position()).scale(i / 8.0));
                    level.sendParticles(ParticleTypes.CLOUD, point.x, point.y + 1.0, point.z, 1, 0.1, 0.1, 0.1, 0.0);
                }
            }
        }
        if (tickCount % 200 == 0) {
            // Forget players who have left the fight.
            stillFor.keySet().removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id)));
            lastSeenAt.keySet().retainAll(stillFor.keySet());
        }
    }

    private void spawnPlanets(ServerLevel level, LivingEntity target, int count) {
        for (int i = 0; i < count; i++) {
            OrreryPlanetEntity planet = FrontierRegistries.ORRERY_PLANET.get().create(level);
            if (planet == null) {
                continue;
            }
            double a = i * Math.PI * 2.0 / count;
            planet.moveTo(getX() + Math.cos(a) * 4.5, getY(), getZ() + Math.sin(a) * 4.5, 0.0F, 0.0F);
            planet.setOrbit(this, a);
            planet.setTarget(target);
            level.addFreshEntity(planet);
        }
    }

    private boolean planetsInOrbit() {
        return !level().getEntitiesOfClass(OrreryPlanetEntity.class, getBoundingBox().inflate(48.0)).isEmpty();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            return false; // its own storm
        }
        if (phase() >= 2 && !level().isClientSide && planetsInOrbit()) {
            amount *= 0.2F;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.gale_orrery.defeated"), false);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.setName(Resonance.barName(this));
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("Phase")));
        if (hasCustomName()) {
            bossEvent.setName(Resonance.barName(this));
        }
    }
}
