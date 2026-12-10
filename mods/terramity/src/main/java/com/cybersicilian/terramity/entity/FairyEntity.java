package com.cybersicilian.terramity.entity;

import com.cybersicilian.terramity.item.PortItems;
import com.cybersicilian.terramity.registry.PortSounds;
import java.util.EnumSet;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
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
 * <p>
 * A fed fairy (#1176; docs/progression/terraria/player-power.md, thin spot 7; Ian, 2026-12-04): glow berries fed by
 * hand bind it to its keeper for a day. It follows them, flees no one, and the block it hovers in glows while it is
 * there (a light block moved as it moves, only where it is dark: no dynamic-light mod); a pink fairy's light is the
 * brightest, since light is its sense. Blue and green fairies each lend their keeper one more sense, which Exile Core
 * reads through {@link OwnableEntity} and its entity tags ({@code critters/FairySenses}). Unfed for a day, it leaves.
 */
public class FairyEntity extends PathfinderMob implements GeoEntity, FlyingAnimal, OwnableEntity {
    public enum Colour { pink, blue, green }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    private final Colour colour;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int dustTime;
    /** Fed fairies: one in-game day of keeping per glow berry. */
    public static final long FED_TICKS = 24000;
    private static final int LIGHT_EVERY = 5, LIGHT_BELOW = 10, FOLLOW_FAR = 24;
    @Nullable
    private UUID keeper;
    private long fedUntil;
    /** The light block standing where it hovers, if any. */
    @Nullable
    private BlockPos lit;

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

    /** The player who fed it, while it is kept. */
    @Override
    public @Nullable UUID getOwnerUUID() {
        return keeper;
    }

    @Nullable
    private Player keeperNear() {
        if (keeper == null) return null;
        Player p = level().getPlayerByUUID(keeper);
        return p == null || !p.isAlive() || p.isSpectator() ? null : p;
    }

    /** Glow berries by hand: kept a day longer by whoever fed it first (another keeper's fairy turns the berry away). */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.GLOW_BERRIES)) return super.mobInteract(player, hand);
        if (keeper != null && !keeper.equals(player.getUUID())) return InteractionResult.PASS;
        if (!level().isClientSide) {
            long now = level().getGameTime();
            keeper = player.getUUID();
            fedUntil = Math.max(fedUntil, now) + FED_TICKS;
            setPersistenceRequired();
            stack.consume(1, player);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY(0.5), getZ(), 3, 0.2, 0.2, 0.2, 0);
            playSound(SoundEvents.CAVE_VINES_PICK_BERRIES, 0.6F, 1.6F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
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
        goalSelector.addGoal(0, new FollowKeeperGoal());
        goalSelector.addGoal(1, new RandomStrollGoal(this, 0.8, 20) {
            @Override
            public boolean canUse() {
                return keeper == null && super.canUse();
            }

            @Override
            protected Vec3 getPosition() {
                RandomSource r = FairyEntity.this.getRandom();
                return FairyEntity.this.position().add((r.nextFloat() * 2 - 1) * 16, (r.nextFloat() * 2 - 1) * 16,
                        (r.nextFloat() * 2 - 1) * 16);
            }
        });
        goalSelector.addGoal(2, new TemptGoal(this, 1.0, Ingredient.of(Items.GLOW_BERRIES), false));
        goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 6.0F, 5.0, 2.0, p -> keeper == null));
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
        if (!level().isClientSide && isAlive()) keep();
    }

    /** Server, every tick: the day runs out, and the light follows it while it is kept. */
    private void keep() {
        if (keeper != null && level().getGameTime() > fedUntil) {
            keeper = null;   // unfed: it goes its own way, and may wander off for good
            ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 4, 0.2, 0.2, 0.2, 0);
        }
        if (tickCount % LIGHT_EVERY != 0) return;
        if (keeper == null) {
            douse();
            return;
        }
        BlockPos at = blockPosition();
        if (at.equals(lit)) return;
        douse();
        if (!level().getBlockState(at).isAir() || level().getRawBrightness(at, 0) >= LIGHT_BELOW) return;
        int glow = colour == Colour.pink ? 15 : 12;
        level().setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, glow), 3);
        lit = at;
    }

    /** Takes its light away, if it still stands. */
    private void douse() {
        if (lit == null) return;
        if (level().isLoaded(lit) && level().getBlockState(lit).is(Blocks.LIGHT)) level().setBlock(lit, Blocks.AIR.defaultBlockState(), 3);
        lit = null;
    }

    @Override
    public void remove(RemovalReason reason) {
        // An unloading chunk keeps its light block: the saved position takes it down again on the next load.
        if (!level().isClientSide && !reason.equals(RemovalReason.UNLOADED_TO_CHUNK) && !reason.equals(RemovalReason.UNLOADED_WITH_PLAYER)) douse();
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return keeper == null && super.removeWhenFarAway(distance);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (keeper != null) tag.putUUID("Keeper", keeper);
        tag.putLong("FedUntil", fedUntil);
        if (lit != null) tag.putLong("Lit", lit.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        keeper = tag.hasUUID("Keeper") ? tag.getUUID("Keeper") : null;
        fedUntil = tag.getLong("FedUntil");
        lit = tag.contains("Lit") ? BlockPos.of(tag.getLong("Lit")) : null;
    }

    /** Stays near its keeper, flying to them when they are far, and to their side when out of reach. */
    private final class FollowKeeperGoal extends Goal {
        private static final double NEAR = 3.0, START = 5.0;
        @Nullable
        private Player target;

        FollowKeeperGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            target = keeperNear();
            return target != null && target.level() == level() && distanceToSqr(target) > START * START;
        }

        @Override
        public boolean canContinueToUse() {
            return target != null && target.isAlive() && target.level() == level() && distanceToSqr(target) > NEAR * NEAR;
        }

        @Override
        public void stop() {
            target = null;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (target == null) return;
            if (distanceToSqr(target) > FOLLOW_FAR * FOLLOW_FAR) {
                moveTo(target.getX(), target.getEyeY() + 0.6, target.getZ(), getYRot(), getXRot());
                getNavigation().stop();
                return;
            }
            getNavigation().moveTo(target.getX(), target.getEyeY() + 0.6, target.getZ(), 1.4);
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
