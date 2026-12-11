package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.rockhound.client.CrystalNestRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Gem pockets' crystal nests (#1513, docs/gemstones.md § Gem pockets): one block for every gem, its gem held in its
 * block entity. Only worldgen places one (Exile Wilderness's gem pocket feature), so it has no item: it comes from the
 * world and breaks into its rough.
 */
public final class CrystalNests {
    /** A nest's glow: enough to light a small pocket, less than an amethyst cluster's. */
    public static final int LIGHT = 7;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<CrystalNestBlock> BLOCK = BLOCKS.registerBlock("crystal_nest", CrystalNestBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(s -> LIGHT).noLootTable());

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalNestBlockEntity>> BE = BLOCK_ENTITIES.register("crystal_nest",
            () -> BlockEntityType.Builder.of(CrystalNestBlockEntity::new, BLOCK.get()).build(null));

    private CrystalNests() {}

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) CrystalNestRenderer.init(modBus);
    }
}
