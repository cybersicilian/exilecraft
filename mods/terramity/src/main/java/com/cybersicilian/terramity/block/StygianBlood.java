package com.cybersicilian.terramity.block;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.spire.Hexed;
import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Stygian blood (specs/trial-spire.md §4.5): a thick, glowing, short-running fluid that fills the Trial Spire's
 * fountain. Anything living that wades in is hexed (half its health when the curse lands) and scalded; the Trial
 * Guardian, which is hexsafe, is instead pulled onto the nearest player, so it can't hide in it; an enchantable item
 * dropped in it takes the curse of vanishing. Upstream's per-tick server tick for its sparks is a client
 * {@code animateTick} here.
 */
public final class StygianBlood {
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Terramity.MOD_ID);
    private static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, Terramity.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> TYPE = TYPES.register("stygian_blood", () -> new FluidType(
            FluidType.Properties.create().canSwim(false).canDrown(false).pathType(PathType.LAVA).adjacentPathType(null)
                    .motionScale(0.014).lightLevel(5).density(8000).viscosity(8000).temperature(5772)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
                    .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH)));

    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, FlowingFluid> SOURCE =
            FLUIDS.register("stygian_blood", () -> new BaseFlowingFluid.Source(properties()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, FlowingFluid> FLOWING =
            FLUIDS.register("flowing_stygian_blood", () -> new BaseFlowingFluid.Flowing(properties()));

    public static final DeferredBlock<LiquidBlock> BLOCK = PortBlocks.BLOCKS.register("stygian_blood", () -> new Blood(
            SOURCE.get(), BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).strength(100F).lightLevel(s -> 5)
                    .emissiveRendering((s, l, p) -> true).noCollission().noLootTable().liquid().replaceable()
                    .pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<Item> BUCKET = PortBlocks.ITEMS.register("stygian_blood_bucket", () -> new BucketItem(
            SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    private StygianBlood() {}

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING).bucket(BUCKET).block(BLOCK)
                .tickRate(20).levelDecreasePerBlock(2).explosionResistance(100F);
    }

    static void init() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        FLUIDS.register(modBus);
    }

    static final class Blood extends LiquidBlock {
        Blood(FlowingFluid fluid, Properties props) {
            super(fluid, props);
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            super.entityInside(state, level, pos, entity);
            if (level.isClientSide) return;
            if (entity instanceof Player p && p.isCreative()) return;
            if (entity instanceof LivingEntity living) {
                if (living.hasEffect(PortEffects.HEXED)) return;
                if (living.getType().is(Hexed.HEXSAFE)) {
                    level.playSound(null, pos, PortSounds.get("hexed"), SoundSource.HOSTILE, 2F, 0.9F + level.random.nextFloat() * 0.2F);
                    Hexed.pullToNearestPlayer(living, 32);
                    return;
                }
                Hexed.hex(living, 10);
                living.hurt(PortDamage.of(level, PortDamage.BLOOD_BOILING, null), 2F);
            } else if (entity instanceof ItemEntity item) {
                curse(level, item.getItem());
            }
        }

        private static void curse(Level level, ItemStack stack) {
            var vanishing = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE);
            if (stack.isEnchantable() && EnchantmentHelper.getItemEnchantmentLevel(vanishing, stack) == 0) stack.enchant(vanishing, 1);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < 0.05F && level.getBlockState(pos.above()).isAir()) {
                level.addParticle(PortParticles.Kind.stygian_particle.type(), pos.getX() + random.nextDouble(), pos.getY() + 1,
                        pos.getZ() + random.nextDouble(), 0, 0.02, 0);
            }
        }
    }
}
