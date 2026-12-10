package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Prism Choir's fight blocks (#3101): the Belfry's mirrors and the Facet Fall's shards. No items, no drops. */
public final class PrismRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** A Choir mirror: unbreakable while it stands, placed and taken away by the Belfry. */
    public static final DeferredBlock<ChoirMirrorBlock> CHOIR_MIRROR = BLOCKS.registerBlock("choir_mirror",
            ChoirMirrorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ)
                    .strength(-1.0F, 3_600_000.0F).noLootTable().sound(SoundType.AMETHYST).noOcclusion()
                    .lightLevel(s -> s.getValue(ChoirMirrorBlock.AT_HOME) ? 6 : 3).pushReaction(PushReaction.BLOCK));
    /** A fallen facet: blocks one beam and shatters, breaks at one hit, gone in 400 ticks (FightBlocks.Laid). */
    public static final DeferredBlock<Block> PRISM_SHARD = BLOCKS.registerSimpleBlock("prism_shard",
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instabreak().noLootTable()
                    .sound(SoundType.AMETHYST_CLUSTER).noOcclusion().lightLevel(s -> 5).pushReaction(PushReaction.DESTROY));
    public static final Supplier<BlockEntityType<ChoirMirrorBlockEntity>> CHOIR_MIRROR_ENTITY =
            BLOCK_ENTITIES.register("choir_mirror", () -> BlockEntityType.Builder.of(
                    ChoirMirrorBlockEntity::new, CHOIR_MIRROR.get()).build(null));

    private PrismRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
