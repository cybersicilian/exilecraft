package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The woods' and waters' birds (#1777): one class, told apart by {@link Kind}. Songbirds, the woodpecker and the
 * kingfisher fly from tree to tree and keep clear of people; the quail and the waders walk. Herons and kingfishers
 * stand by water whose fish tables are good ({@link FishingGround}). They nest and lay through Core's bird nests, which
 * reads them from the Systema. No flocks: Cosy Critters draws those over the canopy (#1460).
 */
public class WildBird extends Animal {
    /** How a bird is built: which model draws it and how it moves. */
    public enum Build { PERCHING, LONG_BILLED, WADING, GROUND }

    public enum Kind {
        THRUSH(Build.PERCHING, 4, 0.9F, WildSounds.THRUSH),
        WREN(Build.PERCHING, 2, 0.6F, WildSounds.WREN),
        FINCH(Build.PERCHING, 3, 0.75F, WildSounds.FINCH),
        WOODPECKER(Build.LONG_BILLED, 4, 0.95F, WildSounds.WOODPECKER),
        KINGFISHER(Build.LONG_BILLED, 3, 0.75F, WildSounds.KINGFISHER),
        HERON(Build.WADING, 8, 1.0F, WildSounds.HERON),
        CRANE(Build.WADING, 10, 1.15F, WildSounds.CRANE),
        QUAIL(Build.GROUND, 4, 1.0F, WildSounds.QUAIL),
        /** The Sky Isle's lark (docs/sky-life.md): sings on the wing over the meadow. */
        DRIFTLARK(Build.PERCHING, 3, 0.7F, WildSounds.DRIFTLARK),
        /** The Gale Isle's swift: screams round the calcite bands. */
        GALE_SWIFT(Build.PERCHING, 3, 0.65F, WildSounds.GALE_SWIFT);

        public final Build build;
        public final double health;
        public final float scale;
        public final Supplier<SoundEvent> voice;
        /** The biomes it lives in: its spawns and its part in the dawn chorus read the same tag. */
        public final TagKey<Biome> home;

        Kind(Build build, double health, float scale, Supplier<SoundEvent> voice) {
            this.build = build;
            this.health = health;
            this.scale = scale;
            this.voice = voice;
            this.home = TagKey.create(Registries.BIOME, ExileWilderness.id("spawns/" + id()));
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public boolean flies() {
            return build == Build.PERCHING || build == Build.LONG_BILLED;
        }

        /** Fishers stand by good water, are tempted and bred with fish, and spawn nowhere else. */
        public boolean fishes() {
            return this == KINGFISHER || this == HERON;
        }

        private TagKey<Item> food() {
            return fishes() ? ItemTags.FISHES : ItemTags.CHICKEN_FOOD;
        }
    }

    public final Kind kind;
    /** Wing beat on the client: the angle now and a tick ago. */
    public float flap, oFlap;

    public WildBird(EntityType<? extends WildBird> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        if (kind.flies()) {
            moveControl = new FlyingMoveControl(this, 10, false);
            setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.DANGER_FIRE, -1.0F);
        }
        addGoals();
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        AttributeSupplier.Builder b = Mob.createMobAttributes().add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.MOVEMENT_SPEED, 0.23);
        return kind.flies() ? b.add(Attributes.FLYING_SPEED, 0.5) : b;
    }

    /** On ground an animal or a parrot would take; a fisher only beside water with good fishing. */
    public static boolean checkSpawnRules(Kind kind, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        boolean ground = below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.PARROTS_SPAWNABLE_ON) || below.is(BlockTags.SAND);
        return ground && isBrightEnoughToSpawn(level, pos) && (!kind.fishes() || FishingGround.near(level, pos, 6));
    }

    /** After the constructor, when the kind is known: {@code Mob} calls registerGoals before it is. */
    private void addGoals() {
        if (level().isClientSide) return;
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        goalSelector.addGoal(3, new TemptGoal(this, 1.1, s -> s.is(kind.food()), false));
        goalSelector.addGoal(4, new AvoidEntityGoal<>(this, Player.class, kind.build == Build.GROUND ? 4.0F : 6.0F, 1.1, 1.4,
                p -> !p.isDiscrete() && !(p instanceof Player q && (isFood(q.getMainHandItem()) || q.isSpectator() || q.isCreative()))));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.1));
        if (kind.fishes()) goalSelector.addGoal(6, new FishingStandGoal(this));
        goalSelector.addGoal(7, kind.flies() ? new WaterAvoidingRandomFlyingGoal(this, 1.0) : new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (!flyer(getType())) return super.createNavigation(level);
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanFloat(true);
        return nav;
    }

    /** Navigation is made in {@code Mob}'s constructor, before {@link #kind} is set, so this asks the type. */
    private static boolean flyer(EntityType<?> type) {
        return WildEntities.kindOf(type).flies();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        oFlap = flap;
        if (!onGround() && !isInWater()) {
            flap += 1.6F;
            if (getDeltaMovement().y < 0) setDeltaMovement(getDeltaMovement().multiply(1.0, 0.6, 1.0));
        } else {
            flap = oFlap = 0;
        }
    }

    public float wing(float partialTick) {
        return onGround() ? 0 : Mth.sin(Mth.lerp(partialTick, oFlap, flap));
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(kind.food());
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob mate) {
        return (AgeableMob) getType().create(level);
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return level().isDay() ? kind.voice.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PARROT_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.CHICKEN_STEP, 0.1F, 1.2F);
    }

    static boolean waterAt(LevelAccessor level, BlockPos pos) {
        return level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER);
    }
}
