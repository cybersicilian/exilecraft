package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.alchemy.FieldVerbs;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The Harmonizer (#3005; the Dissonance's tech road, problems.json {@code dissonance-front}): a nozzle fitted to a
 * turning Create fan or shaft that tunes sour ground back ({@link HarmonizerBlockEntity}). Crafted around a Splinter
 * Core, so the Splinter Matriarch's kill opens it. On registers of its own so the Frontier's main registry does not grow.
 *
 * <p>What sour ground turns back into is the {@code exile_frontier:tunes_to} block data map
 * ({@code data/<ns>/data_maps/block/tunes_to.json}, {@code {"values": {"<sour block>": "<healed block>"}}}), filled
 * beside the sour blocks themselves (#3003). Ground in {@code #exile_core:dissonant_ground} with no entry tunes back to
 * dirt.
 */
public final class Harmonizers {
    private Harmonizers() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** The block a sour block tunes back into. */
    public static final DataMapType<Block, Block> TUNES_TO = DataMapType.builder(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tunes_to"), Registries.BLOCK,
            BuiltInRegistries.BLOCK.byNameCodec()).build();

    /** Copper-hard, mined with a pick; it glows faintly while it runs. */
    public static final DeferredBlock<HarmonizerBlock> HARMONIZER = BLOCKS.registerBlock("harmonizer",
            HarmonizerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F)
                    .sound(SoundType.COPPER).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(HarmonizerBlock.RUNNING) ? 6 : 0));
    public static final DeferredItem<BlockItem> HARMONIZER_ITEM = ITEMS.registerSimpleBlockItem(HARMONIZER,
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final Supplier<BlockEntityType<HarmonizerBlockEntity>> HARMONIZER_ENTITY = BLOCK_ENTITIES.register(
            "harmonizer", () -> BlockEntityType.Builder.of(HarmonizerBlockEntity::new, HARMONIZER.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(Harmonizers::tab);
        modBus.addListener(Harmonizers::dataMaps);
        com.cybersicilian.exile_core.alchemy.ReagentBrews.tuner(Harmonizers::tune);
    }

    private static void dataMaps(RegisterDataMapTypesEvent event) {
        event.register(TUNES_TO);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == FrontierRegistries.TAB.get()) event.accept(HARMONIZER_ITEM.get());
    }

    /**
     * Tunes the block at {@code at} back if it is sour or Starwake ground, with a chime and a spray of notes over it.
     * Returns whether it did. Any purifier of the Dissonance or Starwake can call it (the Harmonizer now; a splashed
     * wash for Dissonance).
     */
    public static boolean tune(ServerLevel level, BlockPos at) {
        BlockState sour = level.getBlockState(at);
        if (!sour.is(FieldVerbs.DISSONANT_GROUND)
                && !sour.is(com.cybersicilian.exile_frontier.starwake.StarwakeGround.STARWAKE_GROUND)) return false;
        Block back = sour.getBlockHolder().getData(TUNES_TO);
        level.setBlock(at, (back != null ? back : Blocks.DIRT).defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.NOTE, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.6);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.6F,
                0.9F + level.random.nextFloat() * 0.3F);
        return true;
    }
}
