package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.BlockGrid;
import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile_core.skills.ArcanaCraftPerks;
import net.minecraft.world.level.block.LecternBlock;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;

/** The room scanner's view of a real level (design bible: room scanner). */
public final class LevelBlockGrid implements BlockGrid {
    private final Level level;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    public LevelBlockGrid(Level level) { this.level = level; }

    /** Blocks with a block entity that close a wall though their shape is open (a sealed belt, #2392); none by default. */
    private static volatile BiPredicate<Level, BlockPos> seal = (level, pos) -> false;

    private static volatile BiPredicate<Level, BlockPos> opening = (level, pos) -> false;

    /** Some partial collision bodies leave the room open even though they support cargo. */
    public static void installOpening(BiPredicate<Level, BlockPos> predicate) { opening = opening.or(predicate); }

    /** Called by a compat that seals (Create's belt bodies), so this class names no mod. */
    public static void installSeal(BiPredicate<Level, BlockPos> sealing) { seal = seal.or(sealing); }

    private BlockState at(int x, int y, int z) { return level.getBlockState(cursor.set(x, y, z)); }

    @Override
    public Kind kind(int x, int y, int z) {
        BlockState s = at(x, y, z);
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock
                || hatch(s, x, y, z)) return Kind.DOOR;
        if (!s.isAir() && RoomAirflow.window(s)) return Kind.WINDOW;
        if (s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) return Kind.WINDOW;
        if (s.getBlock() instanceof com.cybersicilian.exile_core.storage.StorageBoxBlock
                && com.cybersicilian.exile_core.skills.BuiltWork.recessed(level,cursor))return Kind.WALL;
        if (s.hasBlockEntity() && seal.test(level, cursor)) return Kind.WALL;   // a sealed belt (#2392)
        if (s.hasBlockEntity() && opening.test(level, cursor)) return Kind.OPEN;
        boolean solid = s.isCollisionShapeFullBlock(level, cursor);
        // Chiseled blocks in a shell must remain boundaries even when their shape is partial; a full block of
        // decoration (a Chipped variant, a timber frame) is wall too, scored as the shell's detail work (#921). The
        // furniture table files most of these under "decor", so both names count (2026-12-10: timber-framed town
        // houses leaked through their own frames and never read as rooms).
        FurnitureSpec spec = FurnitureTable.INSTANCE.forBlock(s);
        if (spec != null && (solid && (HomeScore.DECORATION.equals(spec.category()) || "decor".equals(spec.category()))
                || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("chiselsandbits"))) return Kind.WALL;
        // A lamp or torch is a light the fill walks through; a glowing full block is part of the wall.
        if (s.getLightEmission(level, cursor) > 0 && !solid) return Kind.LIGHT;
        // Stairs and slabs are walls and roofs first: the furniture table lists wooden stairs as seats, which let every
        // stair-roofed house leak to the sky (2026-12-10, #3198). The seat still counts, from the room's shell.
        if (s.getBlock() instanceof StairBlock || s.getBlock() instanceof SlabBlock) return Kind.WALL;
        if (spec != null || s.is(BlockTags.CLIMBABLE) || (s.getBlock() instanceof LecternBlock && ArcanaCraftPerks.illuminated(level, cursor))) return Kind.OPEN;
        if (s.isAir() || s.getCollisionShape(level, cursor).isEmpty()) return Kind.OPEN;
        return Kind.WALL;
    }

    /** A trapdoor with a way through it, up and down: the door to a loft or a cellar, not a shutter or a table's edge. */
    private boolean hatch(BlockState s, int x, int y, int z) {
        if (!(s.getBlock() instanceof TrapDoorBlock)) return false;
        boolean through = !at(x, y + 1, z).isCollisionShapeFullBlock(level, cursor) && !at(x, y - 1, z).isCollisionShapeFullBlock(level, cursor);
        at(x, y, z);   // the caller reads this cell on
        return through;
    }

    @Override
    public Step step(int x, int y, int z) {
        BlockState s = at(x, y, z);
        if (s.is(BlockTags.CLIMBABLE)) return Step.CLIMB;
        if (s.getBlock() instanceof StairBlock && s.getValue(StairBlock.HALF) == Half.BOTTOM) return Step.valueOf(s.getValue(StairBlock.FACING).name());
        if (s.getBlock() instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == SlabType.BOTTOM) return Step.HALF;
        return Step.NONE;
    }

    /** Bare ground: dirt, sand, gravel, raw rock and ore, as the world made it ({@link RoomScan}'s unworked walls). */
    public static final TagKey<Block> UNWORKED =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("exile_core", "room_unworked"));

    /**
     * Bare ground, or a tree's own leaves (not persistent: nobody placed them), so a forest canopy is no ceiling anyone
     * worked and the shade under it is no room. Placed leaves, a hedge wall, stay worked.
     */
    @Override
    public boolean unworked(int x, int y, int z) {
        BlockState s = at(x, y, z);
        return s.is(UNWORKED) || s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT);
    }

    /** The second block of a two-block piece (a bed's foot, the top of a wardrobe): the piece is counted once. */
    private static boolean secondHalf(BlockState s) {
        return s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT
                || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    @Override
    public Iterable<com.cybersicilian.exile.rules.RoomScan.Placed> adornments() {
        return com.cybersicilian.exile_core.skills.GemAdornments.in(level);
    }

    @Override
    public FurnitureSpec furniture(int x, int y, int z) {
        BlockState s = at(x, y, z);
        if (secondHalf(s)) return null;
        if (s.getBlock() instanceof LecternBlock && ArcanaCraftPerks.illuminated(level, cursor))
            return new FurnitureSpec("exile_core:gilded_page", HomeScore.DECORATION, 1.0, "", 1);
        // A mounted hunt trophy scores as a trophy, not as the banner or head it is made of (#299).
        if (s.hasBlockEntity() && HuntTrophies.species(level.getBlockEntity(cursor)).isPresent()) {
            FurnitureSpec trophy = FurnitureTable.INSTANCE.forKey(HuntTrophies.FURNITURE_ROW);
            if (trophy != null) return trophy;
        }
        FurnitureSpec block = FurnitureTable.INSTANCE.forBlock(s);
        return block != null ? com.cybersicilian.exile_core.lumber.Joinery.grade(level, cursor, block) : hung(cursor);
    }

    /** Hung decor in each scanned section, keyed by cell (#851); looked up once per section per scan. */
    private final Map<Long, Map<Long, FurnitureSpec>> hungBySection = new HashMap<>();

    /**
     * A hung entity's row at this cell: a painting, Exposure's photograph frames or a butterfly scroll by entity type,
     * and an item frame by what it holds (a photograph), from the same furniture table ({@code exile/furniture/hung.json}).
     */
    private FurnitureSpec hung(BlockPos pos) {
        Map<Long, FurnitureSpec> section = hungBySection.computeIfAbsent(SectionPos.asLong(pos), k -> {
            Map<Long, FurnitureSpec> found = new HashMap<>();
            SectionPos sp = SectionPos.of(pos);
            AABB box = new AABB(sp.minBlockX(), sp.minBlockY(), sp.minBlockZ(), sp.maxBlockX() + 1, sp.maxBlockY() + 1, sp.maxBlockZ() + 1);
            for (Entity e : level.getEntitiesOfClass(Entity.class, box, LevelBlockGrid::mayHang)) {
                FurnitureSpec spec = hungSpec(e);
                if (spec != null) found.putIfAbsent(e.blockPosition().asLong(), spec);
            }
            return found;
        });
        return section.get(pos.asLong());
    }

    private static boolean mayHang(Entity e) { return e instanceof HangingEntity || hungSpec(e) != null; }

    /** Whether this entity can be hung decor the grid reads as furniture (a painting, a framed photograph). */
    public static boolean hangs(Entity e) { return mayHang(e); }

    static FurnitureSpec hungSpec(Entity e) {
        // A flying banner has two faces but only the front represents an item.
        if (e instanceof net.minecraft.world.entity.Display.ItemDisplay face && face.getTags().contains("BF_Flag1")) {
            var flag = face.getSlot(0).get();
            if (flag.getItem() instanceof net.minecraft.world.item.BannerItem banner) {
                if (HuntTrophies.species(flag).isPresent()) return FurnitureTable.INSTANCE.forKey(HuntTrophies.FURNITURE_ROW);
                return FurnitureTable.INSTANCE.forBlock(banner.getBlock().defaultBlockState());
            }
        }
        if (e instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
            if (com.cybersicilian.exile_core.skills.TailoringPerks.isPatterned(frame.getItem()))
                return new FurnitureSpec(BuiltInRegistries.ITEM.getKey(frame.getItem().getItem()).toString(), "patterned_cloth", 2, "any", 0);
            if (com.cybersicilian.exile_core.skills.TailoringPerks.isTooled(frame.getItem()))
                return new FurnitureSpec(BuiltInRegistries.ITEM.getKey(frame.getItem().getItem()).toString(), "tooled_leather", 2, "any", 0);
            FurnitureSpec held = FurnitureTable.INSTANCE.forKey(BuiltInRegistries.ITEM.getKey(frame.getItem().getItem()));
            var exhibit = com.cybersicilian.exile_core.skills.CuratedFrames.exhibit(frame);
            if (exhibit != null && (held == null || !held.roomHint().equals("museum")))
                return held == null ? exhibit : new FurnitureSpec(held.id(),exhibit.category(),held.value(),exhibit.roomHint(),held.act());
            if (held != null) return held;
        }
        return FurnitureTable.INSTANCE.forKey(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    }
}
