package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A star streaking across the night sky (docs/bosses/01-tolling-ring.md § The memorable moment, #2592): an effect
 * with no hitbox, sent by the server and drawn by every client as a trail of the Ring's own star particles
 * ({@code boss_particles/tolling_ring.json}: {@code star}). One goes over with each of the Last Hour's twelve strokes,
 * all on one bearing; the long one at its death is the first star of the Second Starfall, and its crater lands the way
 * the streaks pointed. Its course follows from its synced bearing and kind alone, so every client draws the same
 * streak without position updates; it is never saved.
 */
public class StarStreak extends Entity {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE,
            ExileFrontier.MOD_ID);
    public static final Supplier<EntityType<StarStreak>> TYPE = ENTITIES.register("star_streak",
            () -> EntityType.Builder.<StarStreak>of(StarStreak::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .noSave().noSummon().fireImmune().clientTrackingRange(16).updateInterval(20)
                    .build(ExileFrontier.MOD_ID + ":star_streak"));

    private static final EntityDataAccessor<Float> BEARING = SynchedEntityData.defineId(StarStreak.class,
            EntityDataSerializers.FLOAT);
    /** The death's long star, from the zenith to the horizon, rather than a stroke's short one. */
    private static final EntityDataAccessor<Boolean> LONG = SynchedEntityData.defineId(StarStreak.class,
            EntityDataSerializers.BOOLEAN);
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    /** How far over the fight a stroke's star crosses, and how high it starts. */
    private static final double HIGH = 70.0;
    private static final double LONG_HIGH = 110.0;
    private static final int LIFE = 30;
    private static final int LONG_LIFE = 70;

    public StarStreak(EntityType<? extends StarStreak> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }

    /**
     * Sends a star over {@code over} along {@code bearing} (radians from +x toward +z): a stroke's, crossing the sky
     * overhead, or the death's {@code long} one, falling from the zenith to the horizon, with a whistle.
     */
    public static void launch(ServerLevel level, Vec3 over, float bearing, boolean isLong) {
        StarStreak star = TYPE.get().create(level);
        if (star == null) return;
        star.entityData.set(BEARING, bearing);
        star.entityData.set(LONG, isLong);
        Vec3 dir = new Vec3(Mth.cos(bearing), 0.0, Mth.sin(bearing));
        Vec3 from = over.add(dir.scale(isLong ? -10.0 : -45.0)).add(0.0, isLong ? LONG_HIGH : HIGH, 0.0);
        star.moveTo(from.x, Math.min(from.y, level.getMaxBuildHeight() + 40.0), from.z);
        level.addFreshEntity(star);
        level.playSound(null, over.x, over.y + 20.0, over.z, TollingRingNotes.sound("star_fall"), SoundSource.AMBIENT,
                isLong ? 8.0F : 3.0F, isLong ? 0.6F : 1.0F);
    }

    /** Its step each tick: along its bearing, and down (the long one steeply, to the horizon). */
    private Vec3 step() {
        float bearing = entityData.get(BEARING);
        boolean isLong = entityData.get(LONG);
        return new Vec3(Mth.cos(bearing), 0.0, Mth.sin(bearing)).scale(isLong ? 2.4 : 3.0)
                .add(0.0, isLong ? -1.5 : -0.5, 0.0);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 was = position();
        Vec3 now = was.add(step());
        setPos(now.x, now.y, now.z);
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++) { // its trail: the head bright, the tail thinning behind it
                Vec3 at = was.lerp(now, i / 4.0);
                level().addParticle(FX.get("star"), at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        } else if (tickCount > (entityData.get(LONG) ? LONG_LIFE : LIFE)) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BEARING, 0.0F);
        builder.define(LONG, false);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
