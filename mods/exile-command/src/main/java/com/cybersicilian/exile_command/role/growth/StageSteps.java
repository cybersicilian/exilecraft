package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_core.storage.PackStorage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * A stage's blocks as the steps builders take, in Millénaire's order (Kinniken's placement phases, #2508): first what
 * comes out (air in the stage), then the structure (blocks a walker bumps into), then the fittings that hang on it
 * (doors, torches, beds, chests, carpets), and last the heads of beds, so no half is ever set before the half that pays
 * for it. Read from the stage's structure file once and kept, in plan coordinates; {@link #turned} gives them turned
 * and set at an origin, keeping a variant's stages in one footprint (its first stage's).
 */
public final class StageSteps {
    /** The order steps are taken in. */
    public enum Phase {
        CLEAR, STRUCTURE, FITTING, LAST
    }

    /** One block of a stage: where (in plan coordinates, or in the world once {@link #turned}), what, and when. */
    public record Step(BlockPos rel, BlockState state, Phase phase) {
        /** The item the town's stores pay for it: none for air or a half another half paid for. */
        public Item cost() {
            return state.isAir() ? Items.AIR : new GapBook.Gap(rel, state, 0).cost();
        }
    }

    /** A stage's steps in order, and what it costs the stores, by item. */
    public record Steps(List<Step> steps, Map<Item, Integer> cost) {
    }

    private static final Map<ResourceLocation, Optional<Steps>> CACHE = new ConcurrentHashMap<>();

    private StageSteps() {
    }

    /** Forgets every read stage (a data reload may have changed them). */
    public static void forget() {
        CACHE.clear();
        Fittings.forget(); // fitted stages are read from these (#2451)
    }

    /** A stage's steps in plan coordinates; empty when its structure file is missing. */
    public static Optional<Steps> of(ServerLevel level, ResourceLocation structure) {
        return CACHE.computeIfAbsent(structure, id -> level.getStructureManager().get(id).map(t -> read(level, t)));
    }

    private static Steps read(ServerLevel level, StructureTemplate template) {
        CompoundTag nbt = template.save(new CompoundTag());
        ListTag paletteTag = nbt.contains("palette", Tag.TAG_LIST) ? nbt.getList("palette", Tag.TAG_COMPOUND)
                : nbt.getList("palettes", Tag.TAG_LIST).getList(0);
        List<BlockState> palette = new ArrayList<>();
        for (Tag t : paletteTag) palette.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), (CompoundTag) t));
        // The plan's vanilla chests and barrels are retired (#3437): its builders set the pack's, in the building's wood.
        ListTag blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
        List<BlockState> placed = new ArrayList<>(blocks.size());
        for (Tag t : blocks) {
            int i = ((CompoundTag) t).getInt("state");
            if (i >= 0 && i < palette.size()) placed.add(palette.get(i));
        }
        String wood = PackStorage.woodOf(placed).orElse(PackStorage.FALLBACK_WOOD);
        palette.replaceAll(s -> PackStorage.replace(s, wood));
        List<Step> steps = new ArrayList<>();
        for (Tag t : blocks) {
            CompoundTag b = (CompoundTag) t;
            int i = b.getInt("state");
            if (i < 0 || i >= palette.size()) continue;
            ListTag p = b.getList("pos", Tag.TAG_INT);
            BlockState s = palette.get(i);
            steps.add(new Step(new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2)), s, phase(s)));
        }
        // Phase first, then bottom up, so every layer stands on the one below; ties by x, z for a steady order.
        steps.sort(Comparator.comparing(Step::phase).thenComparingInt(s -> s.rel().getY())
                .thenComparingInt(s -> s.rel().getX()).thenComparingInt(s -> s.rel().getZ()));
        return price(steps);
    }

    /** Substitute both halves together before pricing. A pack without the camp fittings keeps the template bill. */
    static Steps shelter(Steps base) {
        var beds = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("meadow:straw_bed"))
                .filter(b -> b instanceof BedBlock && b.asItem() != Items.AIR);
        var doors = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:wattle_door"))
                .filter(b -> b instanceof DoorBlock && b.asItem() != Items.AIR);
        return price(base.steps().stream().map(s -> {
            var old = s.state();
            var block = old.getBlock();
            if (block instanceof DoorBlock) block = doors.orElse(block);
            if (block instanceof BedBlock) block = beds.orElse(block);
            if (old.is(block)) return s;
            var state = block.withPropertiesOf(old);
            return new Step(s.rel(), state, phase(state));
        }).toList());
    }

    private static Steps price(List<Step> steps) {
        Map<Item, Integer> cost = new LinkedHashMap<>();
        for (Step s : steps) if (s.cost() != Items.AIR) cost.merge(s.cost(), 1, Integer::sum);
        return new Steps(List.copyOf(steps), Map.copyOf(cost));
    }

    /** Kinniken's split: air comes out first, the frame goes up, then what depends on it. */
    static Phase phase(BlockState s) {
        if (s.isAir()) return Phase.CLEAR;
        if (s.hasProperty(BlockStateProperties.BED_PART)) {
            return s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD ? Phase.LAST : Phase.FITTING;
        }
        if (s.hasBlockEntity() || !s.blocksMotion() || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.BANNERS)
                || s.is(BlockTags.SIGNS) || s.is(BlockTags.BUTTONS) || s.is(BlockTags.PRESSURE_PLATES) || s.is(BlockTags.RAILS)
                || s.is(BlockTags.CANDLES) || s.is(BlockTags.FLOWER_POTS) || s.is(BlockTags.WOOL_CARPETS)) {
            return Phase.FITTING;
        }
        return Phase.STRUCTURE;
    }

    /** Settings that turn a plan by {@code rotation} about its corner. */
    static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation);
    }

    /**
     * Where a plan position stands in the world: turned by {@code rotation} and shifted so the variant's footprint
     * ({@code base}, its first stage's size) starts at {@code origin} whatever the turn.
     */
    public static BlockPos place(BlockPos origin, Rotation rotation, BlockPos base, BlockPos rel) {
        StructurePlaceSettings settings = settings(rotation);
        BlockPos a = StructureTemplate.calculateRelativePosition(settings, BlockPos.ZERO);
        BlockPos b = StructureTemplate.calculateRelativePosition(settings, base.offset(-1, -1, -1));
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), 0, Math.min(a.getZ(), b.getZ()));
        return origin.offset(StructureTemplate.calculateRelativePosition(settings, rel).subtract(min));
    }

    /** The footprint's x and z extent once turned. */
    public static int[] footprint(BlockPos base, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? new int[] {base.getZ(), base.getX()} : new int[] {base.getX(), base.getZ()};
    }

    /** A stage's steps turned and set at {@code origin}, in order. */
    public static List<Step> turned(Steps steps, BlockPos origin, Rotation rotation, BlockPos base) {
        List<Step> out = new ArrayList<>(steps.steps().size());
        for (Step s : steps.steps()) {
            out.add(new Step(place(origin, rotation, base, s.rel()), s.state().rotate(rotation), s.phase()));
        }
        return out;
    }

    /** What is left to pay of a stage from step {@code from} on, by item. */
    public static Map<Item, Integer> owing(List<Step> steps, int from) {
        Map<Item, Integer> out = new HashMap<>();
        for (int i = Math.max(0, from); i < steps.size(); i++) {
            Item c = steps.get(i).cost();
            if (c != Items.AIR) out.merge(c, 1, Integer::sum);
        }
        return out;
    }
}
