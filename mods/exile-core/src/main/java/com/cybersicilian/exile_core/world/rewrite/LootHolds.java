package com.cybersicilian.exile_core.world.rewrite;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.loot.find.FindBlock;
import com.cybersicilian.exile_core.loot.find.Finds;
import com.cybersicilian.exile_core.loot.find.Fixtures;
import com.cybersicilian.exile_core.world.structure.PieceView;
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
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * Nothing a structure places is storage (docs/loot-finds.md; Ian, 2026-12-11). Every container a structure places is
 * judged here, from any mod's template ({@link StructureRewrites}) or one of the pack's builders ({@link #forLoot}):
 * <ul>
 *   <li><b>A find</b> ({@code loot/find}): storage that always becomes one ({@code #exile_core:finds/from}: chests,
 *   barrels, the pack's crates, baskets and sacks; {@code #exile_core:finds/as_coffer}: shulker boxes, crypt chests)
 *   and any other container given a loot table (an urn, a modded cupboard). It keeps its table, seed and items,
 *   and takes a look from what it was and the building around it ({@link #look}): an urn for
 *   {@code #exile_core:loot_holds/as_pot}, a coffer for {@code #exile_core:finds/as_coffer} or among dressed stone, a
 *   sack among bedding, else a crate.</li>
 *   <li><b>A fixture</b> ({@link Fixtures}): any other container placed empty (a cupboard, a drawer, a cabinet) keeps
 *   its look and is marked so that it never drops itself.</li>
 * </ul>
 * Some stay as they are: {@code #exile_core:loot_holds/kept} (a locked treasure chest, a spawner or a cannon that reads
 * a table), what Lootr never converts ({@code #lootr:convert/blacklist}: dispensers, droppers, hoppers, furnaces),
 * trapped chests with loot (their traps; Lootr takes them), decorated pots (smashing one is the verb; Lootr takes
 * those with loot), {@code #exile_core:finds/not_fixtures} when empty (stations the rewrite replaces, jukeboxes), and blocks
 * whose entity is no container (suspicious sand and gravel, brushed).
 */
public final class LootHolds {
    private static final TagKey<Block> NEVER = block("lootr", "convert/blacklist");
    private static final TagKey<BlockEntityType<?>> NEVER_ENTITY = TagKey.create(Registries.BLOCK_ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("lootr", "convert/blacklist"));
    private static final TagKey<Block> KEPT = block(ExileCore.MODID, "loot_holds/kept");
    private static final TagKey<Block> AS_POT = block(ExileCore.MODID, "loot_holds/as_pot");
    private static final TagKey<Block> TRAPPED = block("c", "chests/trapped");
    private static final TagKey<Block> ITEMS_ONLY = block(ExileCore.MODID, "items_only");
    /** Per block, the type of the container its entity is, or empty when it has no container. */
    private static final Map<Block, Optional<BlockEntityType<?>>> CONTAINERS = new ConcurrentHashMap<>();

    private LootHolds() {
    }

    private static TagKey<Block> block(String ns, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    /** What a structure's container becomes. */
    enum Hold { FIND, FIXTURE }

    /** What the template block at {@code info} (standing as {@code s}) becomes, or null when it stays. */
    @Nullable
    static Hold judge(StructureBlockInfo info, BlockState s) {
        if (s.getBlock() instanceof FindBlock || stays(s)) return null;
        CompoundTag nbt = info.nbt();
        boolean loot = nbt != null && nbt.contains("LootTable");
        if (s.is(Blocks.DECORATED_POT)) return null;
        if (s.is(TRAPPED)) return loot ? null : Hold.FIXTURE;
        if (s.is(Finds.FROM) || s.is(Finds.AS_COFFER)) return Hold.FIND;
        if (loot) return Hold.FIND;
        if (s.is(Finds.NOT_FIXTURES) || Fixtures.marked(nbt)) return null;
        return Hold.FIXTURE;
    }

    /** Kept as built: no container, a kept block, or one Lootr never converts (a working dispenser, a furnace). */
    private static boolean stays(BlockState s) {
        if (s.is(KEPT) || s.is(NEVER)) return true;
        Optional<BlockEntityType<?>> type = container(s);
        return type.isEmpty() || BuiltInRegistries.BLOCK_ENTITY_TYPE.wrapAsHolder(type.get()).is(NEVER_ENTITY);
    }

    /** Whether a piece has anything for {@link #rewrite} to do. */
    static boolean touches(StructureBlockInfo info) {
        return judge(info, info.state()) != null;
    }

    /** Turns block {@code i} of a piece into a find or a fixture, when it is a container (StructureRewrites' first pass). */
    static void rewrite(PieceView p, int i) {
        BlockState s = p.world(i);
        Hold hold = judge(p.info(i), s);
        if (hold == Hold.FIND) {
            p.set(i, find(s, look(s, p, p.pos(i))), true); // the table, seed and items go with it
        } else if (hold == Hold.FIXTURE) {
            p.setData(i, s, Fixtures.mark(p.info(i).nbt()));
        }
    }

    /** The look a container takes as a find: by what it was, then by the building around it (when there is one). */
    public static FindBlock.Look look(BlockState s, @Nullable PieceView p, @Nullable BlockPos at) {
        if (s.getBlock() instanceof FindBlock f) return f.look();
        if (s.is(AS_POT)) return FindBlock.Look.URN;
        if (s.is(Finds.AS_SACK)) return FindBlock.Look.SACK;
        if (s.is(Finds.AS_COFFER)) return FindBlock.Look.COFFER;
        if (p != null && at != null) {
            if (p.near(at, 1, b -> b.is(Finds.BEDDING))) return FindBlock.Look.SACK;
            if (p.near(at, 1, b -> b.is(Finds.VAULT_STONE))) return FindBlock.Look.COFFER;
        }
        return FindBlock.Look.CRATE;
    }

    /** The find of {@code look} standing where {@code s} stood, facing as it faced (a barrel facing up or down: south). */
    public static BlockState find(BlockState s, FindBlock.Look look) {
        BlockState out = Finds.block(look).defaultBlockState();
        Direction facing = s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : s.hasProperty(BlockStateProperties.FACING) ? s.getValue(BlockStateProperties.FACING) : Direction.SOUTH;
        return facing.getAxis().isHorizontal() ? out.setValue(FindBlock.FACING, facing) : out;
    }

    /**
     * The block a builder places where a loot table goes (landmarks' {@code Placer.loot}, capitals, carts, the Foundry):
     * a decorated pot or a find stays itself; anything else becomes a find of the look it would take by itself.
     */
    public static BlockState forLoot(BlockState s) {
        if (s.getBlock() instanceof FindBlock || s.is(Blocks.DECORATED_POT)) return s;
        return find(s, look(s, null, null));
    }

    /**
     * Furniture that keeps its look when a builder furnishes a room: the find a store of loot becomes ({@link #forLoot})
     * for storage that always becomes one, a pot or a find as it is, else null: a cupboard or a cabinet stays furniture,
     * empty (the Foundry's suites, {@code FoundryFurnish.stocked}).
     */
    @Nullable
    public static BlockState findFor(BlockState s) {
        if (s.getBlock() instanceof FindBlock || s.is(Blocks.DECORATED_POT)) return s;
        return s.is(Finds.FROM) || s.is(AS_POT) || s.is(Finds.AS_COFFER) ? forLoot(s) : null;
    }

    /**
     * A builder places {@code s} at {@code pos} as a template would place it (landmarks' {@code Placer.set} and
     * {@code decor}): storage that always becomes a find ({@code #exile_core:finds/from}) becomes an empty one, set
     * dressing; storage furniture ({@code #exile_core:items_only}: a cabinet) is marked a fixture. Anything else is
     * placed as it is.
     */
    public static void place(LevelAccessor level, BlockPos pos, BlockState s, int flags) {
        boolean store = !(s.getBlock() instanceof FindBlock) && (s.is(Finds.FROM) || s.is(Finds.AS_COFFER)) && !s.is(TRAPPED);
        level.setBlock(pos, store ? forLoot(s) : s, flags);
        if (!store && s.is(ITEMS_ONLY) && !stays(s) && level.getBlockEntity(pos) instanceof BlockEntity be) {
            be.getPersistentData().putBoolean(Fixtures.KEY, true);
            be.setChanged();
        }
    }

    /** Whether a loot table may go in {@code s} as it stands: a find, or a pot. */
    public static boolean asIs(BlockState s) {
        return s.getBlock() instanceof FindBlock || s.is(Blocks.DECORATED_POT);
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
