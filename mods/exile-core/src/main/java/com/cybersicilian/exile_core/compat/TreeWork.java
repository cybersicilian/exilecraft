package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.invoke.MethodHandle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The four tree tonics Dynamic Trees 1.7 has no agent for (#1128), done in Core on its tree API (by name, as
 * {@link TreeTonics}): each takes a tree's root (its rooty soil) and works on the branches above it.
 * <ul>
 *   <li>shrink: the tree comes down a size: every branch thins by one and the thinnest tips fall away.</li>
 *   <li>species: the tree becomes the species of the seed in the pourer's off hand, if it is of the same family
 *       (the branches stay theirs: an oak can become an apple oak, not a birch).</li>
 *   <li>stop: the tree stops growing for good; its root is noted ({@link #stopped}) and Dynamic Trees' soil update
 *       skips it ({@code mixin/TreeStopGrowthMixin}).</li>
 *   <li>strip: the bark comes off every branch whose family has a stripped branch.</li>
 * </ul>
 */
public final class TreeWork {
    public static final Set<String> ACTIONS = Set.of("tree_shrink", "tree_species", "tree_stop", "tree_strip");
    /** The most branch blocks one tonic walks (a giant tree is a few hundred). */
    static final int MAX_BRANCHES = 1024;

    private static final String DT = "com.dtteam.dynamictrees.";
    private static final String BRANCH = DT + "block.branch.BranchBlock", SOIL = DT + "block.soil.SoilBlock",
            SPECIES = DT + "tree.species.Species", FAMILY = DT + "tree.family.Family";
    private static final MethodHandle IS_BRANCH = ByName.method(DT + "tree.TreeHelper", "isBranch", true, boolean.class, BlockState.class);
    private static final MethodHandle RADIUS = ByName.method(BRANCH, "getRadius", false, int.class, BlockState.class);
    private static final MethodHandle SET_RADIUS = ByName.method(BRANCH, "setRadius", false, int.class, LevelAccessor.class,
            BlockPos.class, int.class, Direction.class);
    private static final MethodHandle IS_STRIPPED = ByName.method(BRANCH, "isStrippedBranch", false, boolean.class);
    private static final MethodHandle STRIP = ByName.method(BRANCH, "stripBranch", false, void.class, BlockState.class,
            LevelAccessor.class, BlockPos.class, int.class);
    private static final MethodHandle ROOT = ByName.method(DT + "tree.TreeHelper", "findRootNode", true,
            BlockPos.class, Level.class, BlockPos.class);

    public static BlockPos root(Level level, BlockPos branch) {
        try {
            return ROOT == null ? null : (BlockPos) ROOT.invoke(level, branch);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final MethodHandle SPECIES_AT = ByName.method(DT + "tree.TreeHelper", "getExactSpecies", true, SPECIES,
            Level.class, BlockPos.class);
    private static final MethodHandle FAMILY_OF = ByName.method(SPECIES, "getFamily", false, FAMILY);
    private static final MethodHandle SEED_SPECIES = ByName.method(DT + "item.Seed", "getSpecies", false, SPECIES);
    private static final MethodHandle SET_SPECIES = ByName.method(SOIL, "setSpecies", false, void.class, Level.class,
            BlockPos.class, SPECIES);

    private static final MethodHandle PLANT = ByName.method(SPECIES, "plantSapling", false,
            boolean.class, LevelAccessor.class, BlockPos.class, boolean.class);
    private static final MethodHandle CAP = ByName.method(SPECIES, "getMaxBranchRadius", false, int.class);
    private static final MethodHandle SAPLING = ByName.method(DT + "block.sapling.DynamicSaplingBlock",
            "getSpecies", false, SPECIES);
    private static final MethodHandle LOG = ByName.method(FAMILY, "getPrimitiveLog", false, java.util.Optional.class);

    private static final MethodHandle BRANCH_LOG = ByName.method(BRANCH, "getPrimitiveLog", false, java.util.Optional.class);
    private static final MethodHandle CUT = ByName.method(DT + "tree.TreeHelper", "destroyTree", true, void.class,
            Level.class, BlockPos.class, Player.class, java.util.function.BiConsumer.class);

    /** The actual timber product of this branch family, including add-on species. */
    public static Block timber(BlockState state) {
        if (CUT == null || BRANCH_LOG == null || radius(state) == 0) return null;
        try { return (Block) ((java.util.Optional<?>) BRANCH_LOG.invoke((Object) state.getBlock())).orElse(null); }
        catch (Throwable ignored) { return null; }
    }

    /** Native machine harvest. The tree owns volume, loot and leaf cleanup. The caller receives each drop once. */
    public static boolean harvest(ServerLevel level, BlockPos trunk,
                                  java.util.function.BiConsumer<BlockPos, ItemStack> receive) {
        var state = level.getBlockState(trunk);
        if (timber(state) == null || !trunk.below().equals(root(level, trunk))) return false;
        try {
            CUT.invoke((Level) level, trunk, (Player) null, receive);
        } catch (Throwable error) {
            // A provider may have already changed the world. Never try a second, generic break.
            com.mojang.logging.LogUtils.getLogger().warn("Dynamic tree harvest failed at {}", trunk, error);
        }
        return !level.getBlockState(trunk).is(state.getBlock());
    }

    public static Block log(Block sapling) {
        if (SAPLING == null || !SAPLING.type().parameterType(0).isInstance(sapling)) return null;
        try {
            var family = FAMILY_OF.invoke(SAPLING.invoke(sapling));
            return (Block) ((java.util.Optional<?>) LOG.invoke(family)).orElse(null);
        } catch (Throwable ignored) { return null; }
    }

    /** Identify the timber of a genuine provider seed, including an add-on species. */
    public static Block seedLog(ItemStack seed) {
        if (SEED_SPECIES == null || seed.isEmpty() || !SEED_SPECIES.type().parameterType(0).isInstance(seed.getItem())) return null;
        try {
            Object species = seedSpecies(seed);
            if (species == null) return null;
            return (Block) ((java.util.Optional<?>) LOG.invoke(FAMILY_OF.invoke(species))).orElse(null);
        } catch (Throwable ignored) { return null; }
    }

    public static boolean plant(ServerLevel level, BlockPos at, ItemStack seed) {
        Object species = seedSpecies(seed);
        if (species == null || PLANT == null) return false;
        try { return (boolean) PLANT.invoke(species, level, at, false); }
        catch (Throwable ignored) { return false; }
    }

    /** Let a rooted stump put out a single thin shoot without changing its species or soil. */
    public static boolean shoot(ServerLevel level, BlockPos stump) {
        BlockPos root = stump.below();
        var stem = level.getBlockState(stump);
        if (radius(stem) <= 1 || !level.isEmptyBlock(stump.above()) || stopped(level,root)
                || speciesAt(level,root) == null || SET_RADIUS == null) return false;
        try {
            int radius = (int) SET_RADIUS.invoke(stem.getBlock(),level,stump.above(),1,Direction.DOWN);
            return radius == 1;
        } catch (Throwable ignored) { return false; }
    }

    /** Only families that support thick trunks may claim neighbouring shell cells. */
    public static int limit(ServerLevel level, BlockPos base) {
        Object species = speciesAt(level, base.below());
        try { return species == null ? 0 : (int) CAP.invoke(species); }
        catch (Throwable ignored) { return 0; }
    }

    public static boolean thicken(ServerLevel level, BlockPos base, int target) {
        if (stopped(level, base.below())) return false;
        int cap = Math.min(target, limit(level, base));
        var block = level.getBlockState(base);
        int from = radius(block);
        if (from == 0 || from >= cap || radius(level.getBlockState(base.above())) == 0) return false;
        try {
            int actual = (int) SET_RADIUS.invoke(block.getBlock(), level, base, cap, Direction.DOWN);
            return actual > from;
        } catch (Throwable ignored) { return false; }
    }

    private TreeWork() {}

    /** Whether Dynamic Trees' API answered, so the tonics can work. */
    static boolean ready() {
        return IS_BRANCH != null && RADIUS != null && SET_RADIUS != null && IS_STRIPPED != null && STRIP != null
                && SPECIES_AT != null && FAMILY_OF != null && SEED_SPECIES != null && SET_SPECIES != null;
    }

    /** Works tonic {@code action} on the tree rooted at {@code root}; whether it took. */
    static boolean work(ServerLevel level, BlockPos root, String action, Player by) {
        if (!ready()) return false;
        try {
            return switch (action) {
                case "tree_shrink" -> shrink(level, root);
                case "tree_species" -> graft(level, root, by == null ? ItemStack.EMPTY : by.getOffhandItem());
                case "tree_stop" -> Stopped.of(level).roots.add(root.asLong()) && mark(Stopped.of(level));
                case "tree_strip" -> strip(level, root);
                default -> false;
            };
        } catch (Throwable t) {
            ExileCore.LOGGER.warn("A tree tonic failed: {}", t.toString());
            return false;
        }
    }

    /** Whether the tree rooted at {@code root} was stopped by a tonic. */
    public static boolean stopped(Level level, BlockPos root) {
        return level instanceof ServerLevel s && Stopped.of(s).roots.contains(root.asLong());
    }

    private static boolean mark(Stopped s) { s.setDirty(); return true; }

    /**
     * A Dynamic Trees branch's radius: 1 to 8 on an ordinary tree, more on a giant's thick trunk; 0 when {@code s} is not
     * a branch or the API did not answer. Logging's Lumberlord reads it to know a giant.
     */
    public static int radius(BlockState s) {
        if (IS_BRANCH == null || RADIUS == null) return 0;
        try {
            return (boolean) IS_BRANCH.invoke(s) ? (int) RADIUS.invoke((Object) s.getBlock(), s) : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** The species of the tree rooted at {@code root} (a Dynamic Trees {@code Species}), or null. */
    static Object speciesAt(Level level, BlockPos root) {
        try { return SPECIES_AT == null ? null : SPECIES_AT.invoke(level, root); } catch (Throwable t) { return null; }
    }

    /** The species a seed item plants, or null. */
    static Object seedSpecies(ItemStack seed) {
        try { return SEED_SPECIES == null ? null : SEED_SPECIES.invoke((Object) seed.getItem()); } catch (Throwable t) { return null; }
    }

    private static boolean shrink(ServerLevel level, BlockPos root) throws Throwable {
        List<BlockPos> branches = branches(level, root);
        List<BlockPos> tips = new ArrayList<>();
        List<int[]> thin = new ArrayList<>();
        for (int i = 0; i < branches.size(); i++) {
            BlockPos p = branches.get(i);
            BlockState s = level.getBlockState(p);
            int r = (int) RADIUS.invoke((Object) s.getBlock(), s);
            if (r > 1) thin.add(new int[] {i, r - 1});
            else if (neighbours(level, p) <= 1) tips.add(p);
        }
        for (int[] t : thin) {
            BlockPos p = branches.get(t[0]);
            SET_RADIUS.invoke((Object) level.getBlockState(p).getBlock(), (LevelAccessor) level, p, t[1], (Direction) null);
        }
        for (BlockPos p : tips) level.removeBlock(p, false);
        return !thin.isEmpty() || !tips.isEmpty();
    }

    private static boolean strip(ServerLevel level, BlockPos root) throws Throwable {
        boolean any = false;
        for (BlockPos p : branches(level, root)) {
            BlockState s = level.getBlockState(p);
            Object branch = s.getBlock();
            if ((boolean) IS_STRIPPED.invoke(branch)) continue;
            STRIP.invoke(branch, s, (LevelAccessor) level, p, (int) RADIUS.invoke(branch, s));
            any |= level.getBlockState(p).getBlock() != s.getBlock();
        }
        return any;
    }

    /** Apply an actual seed to compatible rootstock, shared by tonics and the Orchardist. */
    public static boolean graft(ServerLevel level, BlockPos root, ItemStack seed) {
        if (!ready()) return false;
        try { return species(level, root, seed); }
        catch (Throwable t) {
            ExileCore.LOGGER.warn("Cannot graft a living tree at {}: {}", root, t.toString());
            return false;
        }
    }

    private static boolean species(ServerLevel level, BlockPos root, ItemStack seed) throws Throwable {
        if (seed.isEmpty() || !Class.forName(DT + "item.Seed", false, TreeWork.class.getClassLoader()).isInstance(seed.getItem())) return false;
        Object now = SPECIES_AT.invoke((Level) level, root), to = SEED_SPECIES.invoke((Object) seed.getItem());
        if (now == null || to == null || now == to || FAMILY_OF.invoke(now) != FAMILY_OF.invoke(to)) return false;
        // Dynamic Trees keeps a species other than the family's own only on variant soil (that state has the block
        // entity), as its own planting does.
        BlockState soil = level.getBlockState(root);
        if (soil.getBlock().getStateDefinition().getProperty("is_variant") instanceof BooleanProperty variant && !soil.getValue(variant))
            level.setBlock(root, soil.setValue(variant, true), Block.UPDATE_CLIENTS);
        SET_SPECIES.invoke((Object) soil.getBlock(), (Level) level, root, to);
        return SPECIES_AT.invoke((Level) level, root) == to;
    }

    /** The tree's branch blocks, walked from just above the root through touching branches. */
    private static List<BlockPos> branches(ServerLevel level, BlockPos root) throws Throwable {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(root.above());
        while (!next.isEmpty() && out.size() < MAX_BRANCHES) {
            BlockPos p = next.poll();
            if (!seen.add(p) || !(boolean) IS_BRANCH.invoke(level.getBlockState(p))) continue;
            out.add(p);
            for (Direction d : Direction.values()) if (!p.relative(d).equals(root)) next.add(p.relative(d));
        }
        return out;
    }

    private static int neighbours(ServerLevel level, BlockPos p) throws Throwable {
        int n = 0;
        for (Direction d : Direction.values()) if ((boolean) IS_BRANCH.invoke(level.getBlockState(p.relative(d)))) n++;
        return n;
    }

    /** The roots of stopped trees in a level. A felled tree's entry stays (its soil reverts, so nothing reads it). */
    static final class Stopped extends SavedData {
        private static final String NAME = "exile_core_stopped_trees";
        final LongOpenHashSet roots = new LongOpenHashSet();

        static Stopped of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Stopped::new, Stopped::load, null), NAME);
        }

        static Stopped load(CompoundTag tag, HolderLookup.Provider registries) {
            Stopped s = new Stopped();
            for (long l : tag.getLongArray("roots")) s.roots.add(l);
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLongArray("roots", roots.toLongArray());
            return tag;
        }
    }
}
