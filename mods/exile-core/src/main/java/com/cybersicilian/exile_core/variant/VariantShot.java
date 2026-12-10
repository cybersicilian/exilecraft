package com.cybersicilian.exile_core.variant;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A variant mob's own shot (#2182): the shard ({@link Variants.Trait#SHARD_SHOT}) or the souring bolt
 * ({@link Variants.Trait#SOURING_BOLT}), one projectile told apart by {@link #soursTo}. The shard hurts what it hits
 * and shatters; the bolt hurts less and sours the block it strikes into its rule's ground (never a block entity or an
 * unbreakable block). Neither sticks in its target, drops or can be picked up, as the arrows they replace could.
 *
 * <p>It flies flatter than an arrow and leaves a trail (sparks for a shard, reverse-portal motes for a bolt), so a player
 * reads which is coming. It is drawn as its item (an amethyst shard, or an echo shard for the bolt) until it has art of
 * its own. Registers itself ({@link RegisterEvent}), so {@code ExileCore} needs no line.
 */
public final class VariantShot extends ThrowableItemProjectile {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "variant_shot");
    public static final DeferredHolder<EntityType<?>, EntityType<VariantShot>> TYPE = DeferredHolder.create(Registries.ENTITY_TYPE, ID);
    private static final float SHARD_DAMAGE = 2.0F, BOLT_DAMAGE = 1.0F;

    /** The block a bolt sours what it strikes into; empty for a shard. */
    private String soursTo = "";

    public VariantShot(EntityType<? extends VariantShot> type, Level level) {
        super(type, level);
    }

    /** A shot from {@code shooter}'s eyes: a souring bolt when {@code soursTo} names a block, else a shard. */
    public VariantShot(Level level, LivingEntity shooter, String soursTo) {
        super(TYPE.get(), shooter, level);
        arm(soursTo);
    }

    /** A shot from a point, with no shooter (GameTests, dispensers). */
    public VariantShot(Level level, double x, double y, double z, String soursTo) {
        super(TYPE.get(), x, y, z, level);
        arm(soursTo);
    }

    private void arm(String sours) {
        soursTo = sours == null ? "" : sours;
        setItem(new ItemStack(bolt() ? Items.ECHO_SHARD : Items.AMETHYST_SHARD));
    }

    /** A souring bolt, not a shard. */
    public boolean bolt() {
        return !soursTo.isEmpty();
    }

    @Override
    protected Item getDefaultItem() {
        return Items.AMETHYST_SHARD;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.01;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && tickCount > 1) {
            boolean bolt = getItem().is(Items.ECHO_SHARD);
            level().addParticle(bolt ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        result.getEntity().hurt(damageSources().mobProjectile(this, owner), bolt() ? BOLT_DAMAGE : SHARD_DAMAGE);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(level() instanceof ServerLevel level) || !bolt()) return;
        ResourceLocation id = ResourceLocation.tryParse(soursTo);
        Optional<Block> block = id == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(id);
        BlockPos p = hit.getBlockPos();
        BlockState state = level.getBlockState(p);
        if (block.isEmpty() || state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, p) < 0 || state.is(block.get())) return;
        level.setBlockAndUpdate(p, block.get().defaultBlockState());
        level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.0F, 0.7F);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            playSound(bolt() ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8F, 1.6F);
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id != 3) {
            super.handleEntityEvent(id);
            return;
        }
        for (int i = 0; i < 6; i++) {
            level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(),
                    (random.nextDouble() - 0.5) * 0.1, random.nextDouble() * 0.1, (random.nextDouble() - 0.5) * 0.1);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("sours_to", soursTo);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        soursTo = tag.getString("sours_to");
    }

    /** The shot's entity type and the variants' GameTests, on the mod bus. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void register(RegisterEvent e) {
            e.register(Registries.ENTITY_TYPE, helper -> helper.register(ID, EntityType.Builder.<VariantShot>of(VariantShot::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build(ID.toString())));
        }

        @SubscribeEvent
        public static void tests(RegisterGameTestsEvent e) {
            e.register(VariantGameTest.class);
        }
    }
}
