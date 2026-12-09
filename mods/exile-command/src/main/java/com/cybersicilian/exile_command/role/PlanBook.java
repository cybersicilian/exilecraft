package com.cybersicilian.exile_command.role;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What commanders planned from the post (docs/plans/command-post-rts.md, the plan table): the block each spot is to
 * hold. The town's menders raise it from the stores, after the repairs ({@link DamageLedger}); nothing is set free, and
 * a plan whose block the stores lack waits for it. Saved with the dimension and shared by every commander, so a plan
 * outlasts the view that made it. A spot someone fills by hand, or builds over, is struck off by the mender who comes
 * to it. A plan for air is one for taking down ({@link #planClear}): a town's builder clearing a site (#2519).
 */
public final class PlanBook extends GapBook {
    private static final String NAME = "exile_command_plans";
    public static final int CAP = 2048;
    /** Who drew each plan, so raising it trains them in Commanding (#1951). */
    private final Map<Long, UUID> drawers = new HashMap<>();

    private PlanBook() {
        super(CAP);
    }

    public static PlanBook get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(PlanBook::new, PlanBook::load, null), NAME);
    }

    /**
     * Whether a block can be planned: a plain block a walker bumps into, with an item to build it from. Not a block
     * entity (a chest or a turret is placed by hand), not two halves (a door), not what menders leave alone.
     */
    public static boolean plannable(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.hasBlockEntity() && s.blocksMotion()
                && !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getBlock().asItem() != Items.AIR
                && !s.is(DamageLedger.NOT_MENDED);
    }

    /**
     * Plans {@code state} at each of {@code spots} that is open now (air, grass, snow: anything replaceable) and not
     * already waiting on a repair or a plan. Returns how many it planned. A full book takes no more: an old plan is
     * never dropped to make room for a new one.
     */
    public int plan(ServerLevel level, Collection<BlockPos> spots, BlockState state) {
        return plan(level, spots, state, null);
    }

    /** {@link #plan} drawn by {@code by}, who the plans remember. */
    public int plan(ServerLevel level, Collection<BlockPos> spots, BlockState state, @Nullable UUID by) {
        if (!plannable(state)) return 0;
        DamageLedger repairs = DamageLedger.get(level);
        int n = 0;
        for (BlockPos p : spots) {
            if (size() >= CAP) break;
            if (!level.isLoaded(p) || !level.getBlockState(p).canBeReplaced() || repairs.at(p).isPresent()) continue;
            if (put(new Gap(p.immutable(), state, level.getGameTime()))) {
                n++;
                if (by != null) drawers.put(p.asLong(), by);
            }
        }
        return n;
    }

    /**
     * Whether a town's builder may plan a block as a piece of a building (#2508): anything set from an item, or the
     * other half of something that is (a door's top, a bed's head), but no fluid and no air. Wider than
     * {@link #plannable}: a blueprint's fittings (torches, doors, beds, chests) go up this way, after its frame.
     */
    public static boolean buildable(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.is(DamageLedger.NOT_MENDED)
                && (s.getBlock().asItem() != Items.AIR || new Gap(BlockPos.ZERO, s, 0).cost() == Items.AIR);
    }

    /**
     * Plans one piece of a building ({@link #buildable}) at {@code pos} if the spot is open and not already waiting.
     * True when it was planned. Nobody drew it, so raising it trains no commander.
     */
    public boolean planPiece(ServerLevel level, BlockPos pos, BlockState state) {
        if (!buildable(state) || size() >= CAP) return false;
        if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced() || DamageLedger.get(level).at(pos).isPresent()) return false;
        return put(new Gap(pos.immutable(), state, level.getGameTime()));
    }

    /**
     * Whether a builder may take down what stands at {@code pos} (#2519): something there, not a fluid, nothing with an
     * inventory (a chest is emptied by hand), and breakable.
     */
    public static boolean clearable(ServerLevel level, BlockPos pos, BlockState s) {
        return !s.isAir() && !(s.getBlock() instanceof LiquidBlock) && !s.hasBlockEntity() && s.getDestroySpeed(level, pos) >= 0;
    }

    /**
     * Plans taking down what stands at {@code pos} (#2519): a plan for air, which a mender walks to and takes into the
     * stores, drops and all. True when it was planned; false when the book is full, the spot is already waiting, or
     * what stands there is not {@link #clearable}.
     */
    public boolean planClear(ServerLevel level, BlockPos pos) {
        if (size() >= CAP || !level.isLoaded(pos) || !clearable(level, pos, level.getBlockState(pos))) return false;
        if (DamageLedger.get(level).at(pos).isPresent()) return false;
        return put(new Gap(pos.immutable(), Blocks.AIR.defaultBlockState(), level.getGameTime()));
    }

    /** Whether the plan at {@code pos} is one for taking down. */
    public boolean clearing(BlockPos pos) {
        return at(pos).filter(g -> g.state().isAir()).isPresent();
    }

    /** Strikes off the plans at {@code spots}; returns how many there were. */
    public int unplan(Collection<BlockPos> spots) {
        int n = 0;
        for (BlockPos p : spots) {
            if (at(p).isPresent()) {
                clear(p);
                n++;
            }
        }
        return n;
    }

    /** The commander who drew the plan at {@code pos}. */
    public Optional<UUID> drawer(BlockPos pos) {
        return Optional.ofNullable(drawers.get(pos.asLong()));
    }

    @Override
    public void clear(BlockPos pos) {
        super.clear(pos);
        drawers.remove(pos.asLong());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        super.save(tag, registries);
        ListTag list = new ListTag();
        drawers.forEach((pos, by) -> {
            if (at(BlockPos.of(pos)).isEmpty()) return;
            CompoundTag c = new CompoundTag();
            c.putLong("pos", pos);
            c.putUUID("by", by);
            list.add(c);
        });
        tag.put("drawers", list);
        return tag;
    }

    private static PlanBook load(CompoundTag tag, HolderLookup.Provider registries) {
        PlanBook b = read(new PlanBook(), tag, registries);
        for (Tag t : tag.getList("drawers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            b.drawers.put(c.getLong("pos"), c.getUUID("by"));
        }
        return b;
    }
}
