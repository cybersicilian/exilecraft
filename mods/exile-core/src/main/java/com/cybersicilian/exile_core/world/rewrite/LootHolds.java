package com.cybersicilian.exile_core.world.rewrite;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.fml.ModList;

/**
 * Loot lands only in containers Lootr makes per-player (docs/structure-rewrites.md § Loot holds). Lootr takes a
 * container only when its block is in {@code #lootr:convert/blocks}: vanilla chests, barrels, trapped chests, shulker
 * boxes and pots, and the modded chests and barrels tagged {@code #c:chests/wooden} or {@code #c:barrels}. Any other
 * container given a loot table (a Goety urn, a Vitae spirit cache, an Immersive Engineering crate, a Handcrafted
 * cupboard) stays one shared box the first player empties, so it becomes a vanilla stand-in, keeping its facing and
 * its loot table, and Lootr takes that: a chest for {@code #exile_core:loot_holds/as_chest}, a decorated pot for
 * {@code #exile_core:loot_holds/as_pot}, else a barrel.
 *
 * <p>Some stay as they are: {@code #exile_core:loot_holds/kept} (a locked dungeon chest, a spawner or cannon that reads
 * a table), what Lootr never converts ({@code #lootr:convert/blacklist}, by block or entity: dispensers, droppers,
 * hoppers, furnaces) and blocks without a container. Without Lootr nothing changes.
 */
public final class LootHolds {
    private static final TagKey<Block> CONVERTS = block("lootr", "convert/blocks");
    private static final TagKey<Block> NEVER = block("lootr", "convert/blacklist");
    private static final TagKey<BlockEntityType<?>> NEVER_ENTITY = TagKey.create(Registries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("lootr", "convert/blacklist"));
    private static final TagKey<Block> KEPT = block(ExileCore.MODID, "loot_holds/kept");
    private static final TagKey<Block> AS_CHEST = block(ExileCore.MODID, "loot_holds/as_chest");
    private static final TagKey<Block> AS_POT = block(ExileCore.MODID, "loot_holds/as_pot");
    /** Per block, the type of the container its entity is, or empty when it has no container. */
    private static final Map<Block, Optional<BlockEntityType<?>>> CONTAINERS = new ConcurrentHashMap<>();

    private LootHolds() {
    }

    private static TagKey<Block> block(String ns, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    /** Whether Lootr turns this block into its per-player container. */
    public static boolean lootrTakes(BlockState s) {
        return s.is(CONVERTS) && !s.is(NEVER);
    }

    /** Whether a loot table may go in {@code s} as it stands: no stand-in would replace it. */
    public static boolean asIs(BlockState s) {
        return standIn(s) == null;
    }

    /** The block to place where a loot table goes: {@code s}, or the stand-in Lootr takes in its place. */
    public static BlockState forLoot(BlockState s) {
        BlockState to = standIn(s);
        return to != null ? to : s;
    }

    /** A template block with a loot table that Lootr would not take: its stand-in, else null. */
    @Nullable
    static BlockState standIn(StructureBlockInfo info, BlockState world) {
        CompoundTag nbt = info.nbt();
        return nbt != null && nbt.contains("LootTable") ? standIn(world) : null;
    }

    /** The vanilla container that stands in for {@code s} so Lootr takes it, or null when {@code s} stays. */
    @Nullable
    public static BlockState standIn(BlockState s) {
        if (!ModList.get().isLoaded("lootr") || lootrTakes(s) || s.is(KEPT) || s.is(NEVER)) return null;
        Optional<BlockEntityType<?>> type = container(s);
        if (type.isEmpty() || BuiltInRegistries.BLOCK_ENTITY_TYPE.wrapAsHolder(type.get()).is(NEVER_ENTITY)) return null;
        if (s.is(AS_CHEST)) return Rule.carry(s, Blocks.CHEST).setValue(ChestBlock.TYPE, ChestType.SINGLE);
        if (s.is(AS_POT)) return Rule.carry(s, Blocks.DECORATED_POT);
        BlockState barrel = Rule.carry(s, Blocks.BARREL);
        boolean faced = s.hasProperty(BlockStateProperties.FACING) || s.hasProperty(BlockStateProperties.HORIZONTAL_FACING);
        return faced ? barrel : barrel.setValue(BarrelBlock.FACING, Direction.UP);
    }

    /** The type of the container entity a block holds; empty when its entity is no container, or it has none. */
    private static Optional<BlockEntityType<?>> container(BlockState s) {
        return CONTAINERS.computeIfAbsent(s.getBlock(), b -> {
            if (!(b instanceof EntityBlock eb)) return Optional.empty();
            try {
                BlockEntity be = eb.newBlockEntity(BlockPos.ZERO, b.defaultBlockState());
                return be instanceof Container ? Optional.of(be.getType()) : Optional.empty();
            } catch (RuntimeException ex) {
                return Optional.empty();
            }
        });
    }
}
