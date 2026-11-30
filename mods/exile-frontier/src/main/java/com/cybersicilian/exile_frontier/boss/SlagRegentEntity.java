package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Slag Regent, rung 5's Nether-side boss: the slag-forged overseer the old artificer order set over the
 * Nether forges they dug the Foundry to reach. Called with a Kindled Crucible at the Nether landing.
 *
 * <p>Phase one: it walks you down slowly and hits very hard, and every few seconds it stamps out a slag wave.
 * The wave is warned for a second (a ring of flame at its feet, with two gaps in it), then a ring of magma rolls
 * outward along the floor. Anyone still on the ground when it reaches them is burned; jump it, or step through
 * a gap. Phase two (half health): it sheds its slag crust (much less armour, much faster) and starts lobbing
 * molten globs that leave fire for a few seconds. It won't leave its forge; drag it more than 32 blocks and it
 * walks back and cools, healing a little. Its death sets {@code boss/slag_regent}.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: waves come in pairs, one
 * from the Regent and one from behind you. In a Hollow world it learns to answer pillaring: anyone who keeps more
 * than 3 blocks above it for three seconds has a column of magma erupt under them.
 */
public class SlagRegentEntity extends Monster {
    public static final String FLAG = "boss/slag_regent";
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(SlagRegentEntity.class, EntityDataSerializers.INT);
    private static final double LEASH = 32.0;

    private static final double CRUST_ARMOR = 18.0;
    private static final double SHED_ARMOR = 4.0;
    private static final double CRUST_SPEED = 0.2;
    private static final double SHED_SPEED = 0.3;

    private static final int WAVE_PERIOD = 130;
    private static final int WAVE_PERIOD_SHED = 100;
    private static final int WAVE_TELEGRAPH = 20;
    private static final double WAVE_SPEED = 0.45;
    private static final double WAVE_MAX = 16.0;
    /** Half the width of each gap in a wave, in degrees. */
    private static final double GAP_HALF_DEGREES = 14.0;

    private static final int GLOB_PERIOD = 50;
    /** How long a glob's fire burns, in ticks. */
    static final int GLOB_FIRE_TICKS = 100;

    private static final int HOLLOW_ABOVE_TICKS = 60;
    private static final int ERUPT_WARNING = 10;

    /** Hollow seals the fight in (#183). */
    private final ArenaSeal seal = new ArenaSeal(34.0);
    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_12).setDarkenScreen(true);
    private BlockPos arena = BlockPos.ZERO;
    private int waveTimer;
    private final List<Wave> waves = new ArrayList<>();
    private int globTimer;
    /** Fire the globs left, and the game time each one goes out. */
    private final Map<BlockPos, Long> fires = new HashMap<>();
    /** Hollow: how long each player has kept above the Regent, and the eruptions on their way. */
    private final Map<UUID, Integer> aboveTicks = new HashMap<>();
    private final List<Eruption> eruptions = new ArrayList<>();

    /** One slag wave: a ring rolling out from {@code origin}, open at two angles. */
    private static final class Wave {
        final Vec3 origin;
        final double gapA;
        final double gapB;
        int telegraph = WAVE_TELEGRAPH;
        double radius = 1.0;
        final Set<UUID> hit = new HashSet<>();

        Wave(Vec3 origin, double gapA, double gapB) {
            this.origin = origin;
            this.gapA = gapA;
            this.gapB = gapB;
        }

        boolean inGap(double degrees) {
            return Math.abs(Mth.wrapDegrees(degrees - gapA)) < GAP_HALF_DEGREES
                    || Math.abs(Mth.wrapDegrees(degrees - gapB)) < GAP_HALF_DEGREES;
        }
    }

    /** Hollow: a column of magma about to erupt at (x, z). */
    private static final class Eruption {
        final double x;
        final double z;
        final double top;
        int ticks = ERUPT_WARNING;

        Eruption(double x, double z, double top) {
            this.x = x;
            this.z = z;
            this.top = top;
        }
    }

    public SlagRegentEntity(EntityType<? extends SlagRegentEntity> type, Level level) {
        super(type, level);
        xpReward = 0; // No vanilla XP in this pack.
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1400.0)
                .add(Attributes.ARMOR, CRUST_ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, CRUST_SPEED)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public void setArena(BlockPos center) {
        arena = center;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        seal.tick(this, Resonance.hollow(level().getServer()));
        ServerLevel level = (ServerLevel) level();
        if (tickCount % 10 == 0) {
            putOutFires(level, false);
        }

        if (!arena.equals(BlockPos.ZERO) && distanceToSqr(Vec3.atBottomCenterOf(arena)) > LEASH * LEASH) {
            // Out of its forge: it goes home and cools.
            setTarget(null);
            getNavigation().moveTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5, 1.2);
            if (tickCount % 20 == 0) {
                heal(getMaxHealth() * 0.01F);
            }
            waves.clear();
            eruptions.clear();
            aboveTicks.clear();
            waveTimer = 0;
            return;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            waves.clear();
            eruptions.clear();
            return;
        }

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            entityData.set(PHASE, 2);
            shedCrust();
            playSound(SoundEvents.LAVA_EXTINGUISH, 3.0F, 0.4F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MAGMA_BLOCK.defaultBlockState()),
                    getX(), getY() + 2, getZ(), 80, 1, 1.2, 1, 0.2);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.1);
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            // The third phase: its core splits and every wave has a twin.
            entityData.set(PHASE, 3);
            playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.5F);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 50, 1.5, 1, 1.5, 0.15);
        }

        waveTimer++;
        int period = phase() == 1 ? WAVE_PERIOD : WAVE_PERIOD_SHED;
        if (waveTimer >= period - WAVE_TELEGRAPH && waves.isEmpty()) {
            planWaves(target);
            waveTimer = 0;
        }
        tickWaves(level);

        if (phase() >= 2 && ++globTimer >= GLOB_PERIOD) {
            globTimer = 0;
            lobGlobs(level, target);
        }

        if (Resonance.hollow(level.getServer())) {
            watchAbove(level);
        }
        tickEruptions(level);
    }

    /** Phase two: the slag crust falls away. Less armour, more speed. */
    private void shedCrust() {
        AttributeInstance armor = getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(SHED_ARMOR);
        }
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(SHED_SPEED);
        }
    }

    private void planWaves(LivingEntity target) {
        Vec3 home = position();
        waves.add(newWave(home));
        if (phase() >= 3) {
            // A twin from behind the target, so they're caught between two rings.
            Vec3 dir = new Vec3(target.getX() - home.x, 0, target.getZ() - home.z);
            Vec3 behind = dir.lengthSqr() < 1.0E-4 ? home.add(6, 0, 0) : home.add(dir).add(dir.normalize().scale(6.0));
            waves.add(newWave(new Vec3(behind.x, home.y, behind.z)));
        }
        playSound(SoundEvents.LAVA_AMBIENT, 3.0F, 0.5F);
    }

    /** A wave with two gaps, the second roughly across from the first so one is always within reach. */
    private Wave newWave(Vec3 origin) {
        double gap = random.nextDouble() * 360.0;
        return new Wave(origin, gap, gap + 150.0 + random.nextDouble() * 60.0);
    }

    private void tickWaves(ServerLevel level) {
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            if (w.telegraph > 0) {
                // The warning: a ring of flame at its feet, gaps and all.
                if (w.telegraph % 4 == 0) {
                    ringParticles(level, w, 1.8, true);
                }
                if (--w.telegraph == 0) {
                    playSound(SoundEvents.LAVA_POP, 3.0F, 0.4F);
                    playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.4F);
                }
                continue;
            }
            w.radius += WAVE_SPEED;
            if (w.radius > WAVE_MAX) {
                it.remove();
                continue;
            }
            if (tickCount % 2 == 0) {
                ringParticles(level, w, w.radius, false);
            }
            burnRing(w);
        }
    }

    private void ringParticles(ServerLevel level, Wave w, double radius, boolean warning) {
        int points = Math.max(12, (int) (radius * Math.PI * 2.0 / 0.9));
        for (int i = 0; i < points; i++) {
            double deg = i * 360.0 / points;
            if (w.inGap(deg)) {
                continue;
            }
            double rad = Math.toRadians(deg);
            double x = w.origin.x + Math.cos(rad) * radius;
            double z = w.origin.z + Math.sin(rad) * radius;
            if (warning) {
                level.sendParticles(ParticleTypes.FLAME, x, w.origin.y + 0.1, z, 1, 0.05, 0.0, 0.05, 0.0);
            } else {
                level.sendParticles(ParticleTypes.LAVA, x, w.origin.y + 0.1, z, 1, 0.1, 0.0, 0.1, 0.0);
                level.sendParticles(ParticleTypes.FLAME, x, w.origin.y + 0.2, z, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
    }

    /** Burns anyone on the ground that the ring is passing under right now, once per wave. */
    private void burnRing(Wave w) {
        float damage = phase() == 1 ? 10.0F : 13.0F; // the third phase adds a wave, not damage
        AABB reach = new AABB(w.origin, w.origin).inflate(w.radius + 1.0, 2.0, w.radius + 1.0);
        for (Player p : level().getEntitiesOfClass(Player.class, reach, pl -> !pl.isCreative() && !pl.isSpectator())) {
            if (w.hit.contains(p.getUUID()) || !p.onGround() || Math.abs(p.getY() - w.origin.y) > 1.5) {
                continue;
            }
            double dx = p.getX() - w.origin.x;
            double dz = p.getZ() - w.origin.z;
            if (Math.abs(Math.sqrt(dx * dx + dz * dz) - w.radius) > 0.7) {
                continue;
            }
            w.hit.add(p.getUUID());
            if (w.inGap(Math.toDegrees(Math.atan2(dz, dx)))) {
                continue; // stepped through a gap
            }
            p.hurt(damageSources().mobAttack(this), damage);
            p.igniteForSeconds(4.0F);
        }
    }

    private void lobGlobs(ServerLevel level, LivingEntity target) {
        for (int i = -1; i <= 1; i++) {
            MoltenGlobProjectile glob = new MoltenGlobProjectile(level, this);
            glob.setPos(getX(), getEyeY() - 0.2, getZ());
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            // Spread the three sideways around the target.
            double sideX = -dz;
            double sideZ = dx;
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat > 1.0E-4) {
                dx += sideX / flat * i * 2.5;
                dz += sideZ / flat * i * 2.5;
            }
            double dy = target.getY() - glob.getY();
            glob.shoot(dx, dy + flat * 0.35, dz, 1.0F, 3.0F);
            level.addFreshEntity(glob);
        }
        playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.5F);
    }

    /** Called by a {@link MoltenGlobProjectile} for each fire block it sets. */
    void rememberFire(BlockPos pos) {
        fires.put(pos.immutable(), level().getGameTime() + GLOB_FIRE_TICKS);
    }

    /** Puts out the globs' fire that has burned long enough, or all of it. */
    private void putOutFires(ServerLevel level, boolean all) {
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Long>> it = fires.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            if (all || e.getValue() <= now) {
                if (level.getBlockState(e.getKey()).is(BlockTags.FIRE)) {
                    level.removeBlock(e.getKey(), false);
                }
                it.remove();
            }
        }
    }

    /** Hollow: anyone who keeps more than 3 blocks above it for three seconds gets a column of magma. */
    private void watchAbove(ServerLevel level) {
        Set<UUID> seen = new HashSet<>();
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(24.0, 32.0, 24.0),
                pl -> !pl.isCreative() && !pl.isSpectator())) {
            if (p.getY() <= getY() + 3.0) {
                continue;
            }
            seen.add(p.getUUID());
            int ticks = aboveTicks.merge(p.getUUID(), 1, Integer::sum);
            if (ticks >= HOLLOW_ABOVE_TICKS) {
                aboveTicks.put(p.getUUID(), 0);
                eruptions.add(new Eruption(p.getX(), p.getZ(), p.getY()));
                playSound(SoundEvents.LAVA_AMBIENT, 3.0F, 0.3F);
            }
        }
        aboveTicks.keySet().retainAll(seen);
    }

    private void tickEruptions(ServerLevel level) {
        Iterator<Eruption> it = eruptions.iterator();
        while (it.hasNext()) {
            Eruption e = it.next();
            if (e.ticks > 0) {
                // The warning: the floor under them bubbles.
                level.sendParticles(ParticleTypes.LAVA, e.x, getY() + 0.2, e.z, 2, 0.4, 0.0, 0.4, 0.0);
                level.sendParticles(ParticleTypes.SMOKE, e.x, e.top, e.z, 2, 0.3, 0.1, 0.3, 0.01);
                e.ticks--;
                continue;
            }
            it.remove();
            playSound(SoundEvents.BLAZE_SHOOT, 3.0F, 0.3F);
            for (double y = getY(); y <= e.top + 3.0; y += 0.5) {
                level.sendParticles(ParticleTypes.FLAME, e.x, y, e.z, 2, 0.3, 0.1, 0.3, 0.02);
                level.sendParticles(ParticleTypes.LAVA, e.x, y, e.z, 1, 0.3, 0.1, 0.3, 0.0);
            }
            AABB column = new AABB(e.x - 1.0, getY() - 1.0, e.z - 1.0, e.x + 1.0, e.top + 3.0, e.z + 1.0);
            for (Player p : level.getEntitiesOfClass(Player.class, column, pl -> !pl.isCreative() && !pl.isSpectator())) {
                p.hurt(damageSources().mobAttack(this), 12.0F);
                p.igniteForSeconds(5.0F);
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.7, 0));
                p.hurtMarked = true;
            }
        }
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BLAZE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLAZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLAZE_DEATH;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            putOutFires(server, true);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1.5, getZ(), 60, 1.5, 1.5, 1.5, 0.2);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.slag_regent.defeated"), false);
        }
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
        tag.putLong("Arena", arena.asLong());
        // The globs' fire is saved so it still goes out after a reload; the game time is absolute.
        long[] firePos = new long[fires.size()];
        long[] fireUntil = new long[fires.size()];
        int i = 0;
        for (Map.Entry<BlockPos, Long> e : fires.entrySet()) {
            firePos[i] = e.getKey().asLong();
            fireUntil[i] = e.getValue();
            i++;
        }
        tag.putLongArray("FirePos", firePos);
        tag.putLongArray("FireUntil", fireUntil);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.max(1, tag.getInt("Phase")));
        arena = BlockPos.of(tag.getLong("Arena"));
        if (phase() >= 2) {
            shedCrust();
        }
        long[] firePos = tag.getLongArray("FirePos");
        long[] fireUntil = tag.getLongArray("FireUntil");
        fires.clear();
        for (int i = 0; i < Math.min(firePos.length, fireUntil.length); i++) {
            fires.put(BlockPos.of(firePos[i]), fireUntil[i]);
        }
        if (hasCustomName()) {
            bossEvent.setName(Resonance.barName(this));
        }
    }
}
