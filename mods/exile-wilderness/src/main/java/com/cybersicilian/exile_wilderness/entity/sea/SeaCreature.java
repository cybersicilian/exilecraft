package com.cybersicilian.exile_wilderness.entity.sea;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The sea creatures of our own (docs/oceans.md, "Sea creatures of our own"; #3624): twenty-five kinds on one entity
 * class, for the waters and jobs no mod in the pack fills. Each kind has one thing it does ({@link SeaVerbs}); how it
 * gets about is one of four ways ({@link Move}), steered here by a target point, as the sky critters are, with no
 * pathfinding: a swimmer and a drifter hang weightless in water and head for a wet spot, a floor walker and a shore
 * walker keep their weight and walk the bottom. All breathe water; the shore kinds breathe air too.
 *
 * <p>Looks: one model class over boxes that tools/textures/sea_creatures.py writes (client/sea/SeaShapes), first
 * drafts until the creature remodel pipeline draws over them (docs/creatures.md).
 */
public class SeaCreature extends PathfinderMob {
    /** How a kind gets about. */
    public enum Move { SWIM, DRIFT, FLOOR, SHORE }

    public enum Kind {
        //                  move        w      h     hp  speed  dmg wander rise patience
        NARWHAL(Move.SWIM, 1.4F, 1.2F, 30, 0.14, 0, 14, 3, 200),
        BELUGA(Move.SWIM, 1.4F, 1.3F, 30, 0.14, 0, 14, 3, 200),
        WALRUS(Move.SHORE, 1.6F, 1.3F, 40, 0.07, 6, 6, 0, 300),
        LEAFY_SEA_DRAGON(Move.DRIFT, 0.4F, 0.5F, 4, 0.02, 0, 5, 2, 600),
        WOLF_EEL(Move.SWIM, 0.6F, 0.5F, 16, 0.10, 4, 2, 1, 200),
        BASKING_SHARK(Move.SWIM, 2.0F, 1.8F, 50, 0.10, 0, 20, 2, 300),
        HUMPBACK_WHALE(Move.SWIM, 3.4F, 3.0F, 80, 0.12, 0, 24, 4, 300),
        KRILL_SWARM(Move.DRIFT, 0.9F, 0.8F, 2, 0.02, 0, 6, 2, 300),
        MAN_O_WAR(Move.DRIFT, 0.6F, 0.5F, 6, 0.015, 0, 8, 0, 400),
        SARGASSUM_FROGFISH(Move.DRIFT, 0.4F, 0.4F, 6, 0.03, 2, 2, 1, 800),
        LIONFISH(Move.SWIM, 0.5F, 0.5F, 8, 0.05, 0, 6, 2, 200),
        MORAY(Move.SWIM, 0.7F, 0.6F, 20, 0.16, 5, 2, 1, 200),
        CUTTLEFISH(Move.SWIM, 0.5F, 0.4F, 8, 0.06, 0, 8, 2, 160),
        CLEANER_SHRIMP(Move.FLOOR, 0.3F, 0.25F, 2, 0.03, 0, 1, 0, 400),
        WHALE_SHARK(Move.SWIM, 3.0F, 2.5F, 70, 0.11, 0, 24, 3, 300),
        HORSESHOE_CRAB(Move.SHORE, 0.6F, 0.3F, 8, 0.04, 0, 6, 0, 200),
        HERMIT_CRAB(Move.SHORE, 0.35F, 0.35F, 4, 0.04, 0, 5, 0, 200),
        YETI_CRAB(Move.FLOOR, 0.5F, 0.35F, 6, 0.03, 0, 2, 0, 300),
        SIPHONOPHORE(Move.DRIFT, 0.8F, 2.0F, 20, 0.01, 0, 10, 2, 800),
        VAMPIRE_SQUID(Move.SWIM, 0.6F, 0.6F, 8, 0.06, 0, 8, 3, 200),
        OARFISH(Move.SWIM, 0.9F, 0.9F, 24, 0.10, 0, 16, 4, 300),
        SEA_CUCUMBER(Move.FLOOR, 0.5F, 0.4F, 6, 0.02, 0, 5, 0, 300),
        PACK_CRAB(Move.FLOOR, 1.6F, 1.4F, 40, 0.05, 0, 8, 0, 300),
        GULPER_EEL(Move.SWIM, 0.8F, 0.7F, 18, 0.12, 0, 10, 3, 200),
        SNAILFISH(Move.SWIM, 0.4F, 0.35F, 4, 0.05, 0, 6, 2, 160);

        public final Move move;
        public final float width, height;
        final int health, damage, wander, rise, patience;
        final double speed;

        Kind(Move move, float width, float height, int health, double speed, int damage, int wander, int rise, int patience) {
            this.move = move;
            this.width = width;
            this.height = height;
            this.health = health;
            this.speed = speed;
            this.damage = damage;
            this.wander = wander;
            this.rise = rise;
            this.patience = patience;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Kinds that keep to the spot they first stood on: a den, a station, a vent. */
        boolean homebound() {
            return switch (this) {
                case WOLF_EEL, MORAY, CLEANER_SHRIMP, YETI_CRAB, SARGASSUM_FROGFISH -> true;
                default -> false;
            };
        }

        /** The deep's own: counted apart from the surface sea's creatures, so the deep is not starved by the shallows. */
        boolean deep() {
            return switch (this) {
                case YETI_CRAB, SIPHONOPHORE, VAMPIRE_SQUID, OARFISH, SEA_CUCUMBER, PACK_CRAB, GULPER_EEL, SNAILFISH -> true;
                default -> false;
            };
        }

        /** Drawn see-through. */
        public boolean translucent() {
            return this == MAN_O_WAR || this == SIPHONOPHORE || this == SNAILFISH || this == KRILL_SWARM;
        }

        /** Lit from within: drawn at full light. */
        public boolean glows() {
            return this == SIPHONOPHORE;
        }

        public MobCategory category() {
            if (move == Move.SHORE) return MobCategory.CREATURE;
            if (deep()) return MobCategory.UNDERGROUND_WATER_CREATURE;
            return width < 1 ? MobCategory.WATER_AMBIENT : MobCategory.WATER_CREATURE;
        }
    }

    private static final EntityDataAccessor<Integer> TINT = SynchedEntityData.defineId(SeaCreature.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(SeaCreature.class, EntityDataSerializers.BYTE);
    /** {@link #FLAGS} bits: the jaw open, a load on the back, hidden in its own light. */
    public static final int OPEN = 1, LOADED = 2, HIDDEN = 4;
    /** Slots on a pack crab's back. */
    static final int PACK_SLOTS = 18;

    public final Kind kind;
    @Nullable
    BlockPos target;
    @Nullable
    BlockPos home;
    /** Ticks until the kind's verb may act again (a bite, a song, a trade). */
    int cooldown;
    /** The gulper's swallowed lures; the hermit's day of its last trade. */
    long memory;
    @Nullable
    SimpleContainer pack;

    public SeaCreature(EntityType<? extends SeaCreature> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        if (kind == Kind.PACK_CRAB) pack = new SimpleContainer(PACK_SLOTS);
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.ATTACK_DAMAGE, Math.max(1, kind.damage)).add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.FOLLOW_RANGE, 16);
    }

    /** In water (on a floor, for the floor walkers), or on the ground for the shore kinds; then the kind's own rule. */
    public static boolean checkSpawnRules(Kind kind, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        if (kind.move == Move.SHORE) return level.getBlockState(pos.below()).isSolid();
        if (!level.getFluidState(pos).is(FluidTags.WATER)) return false;
        if (kind.move == Move.FLOOR && !level.getBlockState(pos.below()).isSolid() && !level.getBlockState(pos.below(2)).isSolid()) return false;
        return SeaVerbs.spawns(kind, level, pos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TINT, 0xFFFFFF);
        builder.define(FLAGS, (byte) 0);
    }

    /** The colour its skin is drawn in: white, but for the cuttlefish. */
    public int tint() {
        return entityData.get(TINT);
    }

    void tint(int rgb) {
        if (rgb != tint()) entityData.set(TINT, rgb);
    }

    public boolean flag(int bit) {
        return (entityData.get(FLAGS) & bit) != 0;
    }

    void flag(int bit, boolean on) {
        byte now = entityData.get(FLAGS);
        byte next = (byte) (on ? now | bit : now & ~bit);
        if (next != now) entityData.set(FLAGS, next);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (home == null) home = blockPosition();
        boolean wet = isInWater();
        boolean floats = kind.move == Move.SWIM || kind.move == Move.DRIFT;
        setNoGravity(floats && wet);
        if (cooldown > 0) cooldown--;
        BlockPos want = SeaVerbs.tick(this, level);
        BlockPos cleaning = CleaningStation.destination(this, level);
        if (cleaning != null) want = cleaning;
        // This mob steers itself instead of using navigation, so vanilla's leash navigation cannot guide it.
        if (kind == Kind.PACK_CRAB && getLeashHolder() != null) {
            want = distanceToSqr(getLeashHolder()) > 4 ? getLeashHolder().blockPosition() : blockPosition();
        }
        if (want != null) {
            target = want;
        } else if (target == null || target.distToCenterSqr(position()) < 1.5 || random.nextInt(kind.patience) == 0 || !fits(level, target)) {
            target = wander(level);
        }
        double dx = target.getX() + 0.5 - getX(), dy = target.getY() + 0.5 - getY(), dz = target.getZ() + 0.5 - getZ();
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double s = dist < 0.4 ? 0 : speed() / dist;
        Vec3 v = getDeltaMovement();
        if (floats && wet) {
            v = v.add((dx * s - v.x) * 0.15, (dy * s * 0.7 - v.y) * 0.15, (dz * s - v.z) * 0.15);
        } else if (!floats && (onGround() || wet)) {
            v = new Vec3(v.x + (dx * s - v.x) * 0.3, v.y, v.z + (dz * s - v.z) * 0.3);
            if (horizontalCollision && onGround()) jumpFromGround();
        }
        setDeltaMovement(v);
        if (kind == Kind.SEA_CUCUMBER && wet) {
            Vec3 flow = level.getFluidState(blockPosition()).getFlow(level, blockPosition());
            float yaw = (float) SeaCucumberBearing.yaw(flow.x, flow.z);
            setYRot(getYRot() + Mth.wrapDegrees(yaw - getYRot()) * 0.2F);
            yBodyRot = yHeadRot = getYRot();
        } else if (v.x * v.x + v.z * v.z > 1.0E-5) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(getYRot() + Mth.wrapDegrees(yaw - getYRot()) * 0.2F);
            yBodyRot = yHeadRot = getYRot();
        }
    }

    /** Blocks a tick: the kind's own pace, a loaded pack crab slower by up to half (a load slows you, #2246). */
    double speed() {
        if (kind == Kind.PACK_CRAB && pack != null) {
            int full = 0;
            for (int i = 0; i < pack.getContainerSize(); i++) if (!pack.getItem(i).isEmpty()) full++;
            return kind.speed * (1 - 0.5 * full / pack.getContainerSize());
        }
        return kind.speed * (getTarget() != null ? 1.8 : 1);
    }

    boolean fits(Level level, BlockPos p) {
        return kind.move == Move.SHORE || kind.move == Move.FLOOR || level.getFluidState(p).is(FluidTags.WATER);
    }

    /** A spot near here (near home, for a kind that keeps one) the kind can be at; here itself if a few tries find none. */
    BlockPos wander(Level level) {
        BlockPos from = kind.homebound() && home != null ? home : blockPosition();
        boolean bottomDweller = kind == Kind.SNAILFISH && SeaVerbs.snailfishHabitat(level, blockPosition());
        int w = kind.wander, r = kind.rise;
        for (int i = 0; i < 6; i++) {
            BlockPos p = from.offset(random.nextInt(2 * w + 1) - w, r == 0 ? 0 : random.nextInt(2 * r + 1) - r, random.nextInt(2 * w + 1) - w);
            if (fits(level, p) && (!bottomDweller || SeaVerbs.snailfishHabitat(level, p))
                    && (kind != Kind.YETI_CRAB || (level.getFluidState(p).is(FluidTags.WATER)
                    && SeaVerbs.hotNear(level, p, 6)))) return p;
        }
        return blockPosition();
    }

    /** The others of its kind within {@code reach}. */
    java.util.List<SeaCreature> kin(double reach) {
        return level().getEntitiesOfClass(SeaCreature.class, getBoundingBox().inflate(reach), c -> c != this && c.kind == kind);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide) SeaVerbs.struck(this, source);
        return hurt;
    }

    @Override
    public void playerTouch(Player player) {
        super.playerTouch(player);
        if (!level().isClientSide) SeaVerbs.touched(this, player);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        InteractionResult done = SeaVerbs.used(this, player, hand);
        return done != InteractionResult.PASS ? done : super.mobInteract(player, hand);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (pack != null) Containers.dropContents(level, blockPosition(), pack);
        SeaVerbs.died(this, level);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        tag.putLong("Memory", memory);
        HolderLookup.Provider reg = registryAccess();
        if (pack != null) tag.put("Pack", pack.createTag(reg));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // Escape state is transient; vanilla persists invisibility but not our cooldown.
        if (kind == Kind.VAMPIRE_SQUID) setInvisible(false);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        memory = tag.getLong("Memory");
        if (kind == Kind.HERMIT_CRAB) flag(LOADED, memory > 0);
        if (pack != null && tag.contains("Pack", Tag.TAG_LIST)) pack.fromTag(tag.getList("Pack", Tag.TAG_COMPOUND), registryAccess());
    }

    /** All of them breathe water (and the air: a beached swimmer flops, it does not suffocate). */
    @Override
    public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** The surface sea's creatures come and go with the player, as fish do; a beast with a load, a lead or a home stays. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return kind.move != Move.SHORE && kind != Kind.PACK_CRAB
                && !(kind == Kind.GULPER_EEL && memory > 0) && !isLeashed() && !hasCustomName();
    }

    @Override
    public boolean canBeLeashed() {
        return kind == Kind.PACK_CRAB || kind == Kind.SEA_CUCUMBER;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 6;
    }

    /** The siphonophore hangs forty blocks below its bell; the long fish and the whales reach past their boxes too. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return kind == Kind.SIPHONOPHORE ? getBoundingBox().inflate(2, 0, 2).expandTowards(0, -42, 0) : getBoundingBox().inflate(kind.width * 2);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return kind.width >= 1.4F ? SoundEvents.DOLPHIN_HURT : SoundEvents.COD_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return kind.width >= 1.4F ? SoundEvents.DOLPHIN_DEATH : SoundEvents.COD_DEATH;
    }

    /** One bite at whatever it is after, if that is in reach and the last bite is spent; true when it bit. */
    boolean bite(LivingEntity prey, double reach, int rest) {
        if (cooldown > 0 || distanceToSqr(prey) > reach * reach) return false;
        cooldown = rest;
        swing(InteractionHand.MAIN_HAND);
        return doHurtTarget(prey);
    }
}
