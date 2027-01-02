package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import com.cybersicilian.exile_core.skills.ExileSkills;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Resonance Coil (docs/progression/magic-industry.md, seam 2; #558): Act 7's one converter from magic to power.
 * Liquid Resonance goes in by pipe on any face, and FE comes out of every face into whatever takes it (Oritech
 * cables, Crafts &amp; Additions, AE2's energy acceptor). It only goes one way: nothing turns FE back into Resonance.
 * The rates are {@link com.cybersicilian.exile.rules.units.ResonancePower}.
 */
public final class ResonanceCoil extends BaseEntityBlock {
    public static final MapCodec<ResonanceCoil> CODEC = simpleCodec(ResonanceCoil::new);
    static final String OUTPUT = "arcana.resonance_output";

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<ResonanceCoil> BLOCK = BLOCKS.registerBlock("resonance_coil", ResonanceCoil::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.5f, 6f).sound(SoundType.COPPER)
                    .requiresCorrectToolForDrops().lightLevel(s -> 5));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final Supplier<BlockEntityType<ResonanceCoilBlockEntity>> BE = BLOCK_ENTITIES.register("resonance_coil",
            () -> BlockEntityType.Builder.of(ResonanceCoilBlockEntity::new, BLOCK.get()).build(null));

    public ResonanceCoil(BlockBehaviour.Properties props) {
        super(props);
    }

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BE.get(), (be, side) -> be.fluidFace());
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BE.get(), (be, side) -> be.energyFace());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.POWER) e.accept(ITEM);
        });
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    /** The builder's Arcana draws more FE from each mB (#1266, {@code arcana.resonance_output}). */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer p && !(p instanceof FakePlayer) && level.getBlockEntity(pos) instanceof ResonanceCoilBlockEntity be) {
            be.attune(ExileSkills.bonus(p, OUTPUT));
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ResonanceCoilBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BE.get(), ResonanceCoilBlockEntity::serverTick);
    }
}
