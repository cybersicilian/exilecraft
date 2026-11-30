package com.cybersicilian.terramity.entity;

import com.cybersicilian.terramity.item.PortItems;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Terramity's fairies, one class for the three colours. They drift anywhere within 16 blocks, flee a player within 6,
 * follow glow berries and never fall. The port drops the bottle and the revive: a Supplementaries jar holds a fairy
 * (supplementaries:jar_catchable, through tools/guides/critters.json). In place of a death drop a fairy sheds a pinch
 * of fairy dust now and then, as a chicken lays, so dust is gathered by following fairies, not killing them.
 */
public class FairyEntity extends PathfinderMob implements GeoEntity, FlyingAnimal {
    public enum Colour { pink, blue, green }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    private final Colour colour;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int dustTime;

    public FairyEntity(EntityType<? extends FairyEntity> type, Level level, Colour colour) {
        super(type, level);
        this.colour = colour;
        this.xpReward = 0;
        this.moveControl = new FlyingMoveControl(this, 10, true);
        this.setNoGravity(true);
        this.dustTime = nextDustTime(random);
    }

    public Colour colour() {
        return colour;
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FLYING_SPEED, 0.3)
                .add(Attributes.MAX_HEALTH, 1.0).add(Attributes.FOLLOW_RANGE, 16.0);
    }

    /** Overworld, not over water: Terramity's spawn rule. */
    public static boolean canSpawn(EntityType<? extends FairyEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        var biome = level.getBiome(pos);
        return biome.is(BiomeTags.IS_OVERWORLD) && !biome.is(Tags.Biomes.IS_AQUATIC);
    }

    private static int nextDustTime(RandomSource random) {
        return 6000 + random.nextInt(6000);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new RandomStrollGoal(this, 0.8, 20) {
            @Override
            protected Vec3 getPosition() {
                RandomSource r = FairyEntity.this.getRandom();
                return FairyEntity.this.position().add((r.nextFloat() * 2 - 1) * 16, (r.nextFloat() * 2 - 1) * 16,
                        (r.nextFloat() * 2 - 1) * 16);
            }
        });
        goalSelector.addGoal(2, new TemptGoal(this, 1.0, Ingredient.of(Items.GLOW_BERRIES), false));
        goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 6.0F, 5.0, 2.0));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        setNoGravity(true);
        if (!level().isClientSide && isAlive() && --dustTime <= 0) {
            spawnAtLocation(PortItems.FAIRY_DUST.get());
            dustTime = nextDustTime(random);
        }
    }

    @Override
    public boolean isFlying() {
        return true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state,
                                   BlockPos pos) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return PortSounds.get("fairyambient");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_DEATH;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 4, state -> state.setAndContinue(IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
