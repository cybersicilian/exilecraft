package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Every furnace is a multiblock, even the basic ones (Ian, 2026-12-12, #3438; docs/plans/graded-storage-and-hearths.md
 * § 3). The kitchen's single-block heat (Farmer's Delight's stove, Let's Do's stove and its Candlelight looks, Cultural
 * Delights' oven, Let's Do Smoker's smoking station: {@code #exile_core:hearths}) works only as the mouth of a
 * <b>hearth</b>: a chimney breast of masonry ({@code #exile_core:hearth_masonry}) behind it, at least {@link #FLUE}
 * blocks tall above the stove's own level. A stove set against a brick or stone wall already has one.
 *
 * <p>Unformed, using it does nothing but puff dust where the breast is missing (no text; docs/diegetic-feedback.md).
 * Breaking a breast block puts out the stoves it served, and a mouth whose hearth is not whole neither ticks nor stays lit
 * ({@link #canTick}, called for every ticking block entity), so a hopper, a dispenser or a breast knocked out by a piston
 * or an explosion cannot run one unformed either. The built kiln and the bloomery were multiblocks already, and the
 * pit kiln lights only lined on every side but its top (PitKilnBlock.lined).
 */
public final class Hearths {
    private Hearths() {}

    /** The stoves, ovens and smoking stations that are a hearth's mouth. */
    public static final TagKey<Block> MOUTHS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hearths"));
    /** What a chimney breast is built of. */
    public static final TagKey<Block> MASONRY = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hearth_masonry"));
    /** Breast blocks above the mouth's level: the flue. */
    public static final int FLUE = 2;

    // Only tag membership survives a tick. A piston can remove or restore the chimney at any time.
    private static volatile Set<Block> tickMouths;

    public static void init() {
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
            Set<Block> mouths = Collections.newSetFromMap(new IdentityHashMap<>());
            BuiltInRegistries.BLOCK.getTagOrEmpty(MOUTHS).forEach(h -> mouths.add(h.value()));
            tickMouths = mouths;
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Hearths::onUse);
        NeoForge.EVENT_BUS.addListener(Hearths::onBreak);
    }

    /** Whether the mouth at {@code pos} stands in a formed hearth. */
    public static boolean formed(LevelAccessor level, BlockPos pos) {
        return formed(level, pos, level.getBlockState(pos));
    }

    // Tickers only need a yes/no answer. Stop at the first missing stone, without a gaps list.
    private static boolean formed(LevelAccessor level, BlockPos pos, BlockState state) {
        if (state.hasProperty(HorizontalDirectionalBlock.FACING))
            return breast(level, pos, state.getValue(HorizontalDirectionalBlock.FACING).getOpposite());
        for (Direction back : Direction.Plane.HORIZONTAL) if (breast(level, pos, back)) return true;
        return false;
    }

    private static boolean breast(LevelAccessor level, BlockPos pos, Direction back) {
        return breast(level, pos.mutable().move(back));
    }

    private static boolean breast(net.minecraft.world.level.BlockGetter level, BlockPos.MutableBlockPos at) {
        for (int up = 0; up <= FLUE; up++) {
            if (!level.getBlockState(at).is(MASONRY)) return false;
            at.move(Direction.UP);
        }
        return true;
    }

    /**
     * What the hearth at {@code pos} still lacks: the breast cells that are not masonry, behind the mouth's back (its
     * facing's opposite), or behind whichever side comes closest when it has no facing. Empty when formed.
     */
    public static List<BlockPos> gaps(LevelAccessor level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<Direction> backs = new ArrayList<>();
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) backs.add(state.getValue(HorizontalDirectionalBlock.FACING).getOpposite());
        else backs.addAll(Direction.Plane.HORIZONTAL.stream().toList());
        List<BlockPos> best = null;
        for (Direction back : backs) {
            List<BlockPos> missing = new ArrayList<>();
            BlockPos breast = pos.relative(back);
            for (int up = 0; up <= FLUE; up++) {
                BlockPos at = breast.above(up);
                if (!level.getBlockState(at).is(MASONRY)) missing.add(at);
            }
            if (best == null || missing.size() < best.size()) best = missing;
        }
        return best == null ? List.of() : best;
    }

    /**
     * Whether the block entity at {@code pos} may tick: anything but an unformed hearth mouth. An unformed lit mouth is put
     * out. Called from the block-entity tick ({@code BlockEntityTickSkyMixin}); the tag test comes first, so other block
     * entities pay one lookup.
     */
    public static boolean canTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) return true;
        Set<Block> mouths = tickMouths;
        if (mouths == null ? !state.is(MOUTHS) : !mouths.contains(state.getBlock())) return true;
        if (level instanceof ServerLevel server) {
            // A ticking mouth can face a cold chunk. Defer it without loading terrain or extinguishing it.
            Direction facing = state.hasProperty(HorizontalDirectionalBlock.FACING)
                    ? state.getValue(HorizontalDirectionalBlock.FACING) : null;
            boolean unknown = false;
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (Direction back : Direction.Plane.HORIZONTAL) {
                if (facing != null && back != facing.getOpposite()) continue;
                at.set(pos).move(back);
                var chunk = server.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
                if (chunk == null) unknown = true;
                else if (breast(chunk, at)) return true;
            }
            if (unknown) return false;
        } else if (formed(level, pos, state)) return true;
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT))
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, false), Block.UPDATE_ALL);
        return false;
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        Level level = e.getLevel();
        BlockState state = level.getBlockState(e.getPos());
        if (!state.is(MOUTHS)) return;
        if (e.getEntity().isShiftKeyDown() && !e.getItemStack().isEmpty()) return;   // placing a block against it
        List<BlockPos> gaps = gaps(level, e.getPos());
        if (gaps.isEmpty()) return;
        if (e.getEntity() instanceof ServerPlayer player) {
            for (BlockPos gap : gaps) Cue.mark(player, gap);
            Cue.no(player, e.getPos(), Why.MISSING);
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** A breast block broken: the lit mouths it served go out. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level level) || level.isClientSide() || !e.getState().is(MASONRY)) return;
        BlockPos broken = e.getPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int down = 0; down <= FLUE; down++) {
                BlockPos mouth = broken.relative(d).below(down);
                BlockState s = level.getBlockState(mouth);
                if (!s.is(MOUTHS) || !s.hasProperty(BlockStateProperties.LIT) || !s.getValue(BlockStateProperties.LIT)) continue;
                // only a mouth whose back is this column (its facing points away from the breast, toward d)
                if (s.hasProperty(HorizontalDirectionalBlock.FACING) && s.getValue(HorizontalDirectionalBlock.FACING) != d) continue;
                level.setBlock(mouth, s.setValue(BlockStateProperties.LIT, false), Block.UPDATE_ALL);
            }
        }
    }
}
