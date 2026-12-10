package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.explosive.Blasts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Arson's Fuse Trail (25, #1552): a line of ethanol poured on the ground. Sneak-use a bucket of ethanol
 * ({@link CrimeItems#ETHANOL}) on a block's top with the perk and it pours up to {@value #MAX_POUR} blocks on the way
 * you face, over a step up or down, and the bucket comes back empty. Fire beside any of it (flint and steel, a
 * torch's spread, lava) runs the length of the line, a block every {@value #RUN_TICKS} ticks, and whatever burns at
 * its end is fire spread. The arson is judged where the line is lit, as any lighting is ({@link Arson#onLight}).
 */
public final class FuseTrail extends Block {
    public static final String PERK = "arson.fuse_trail";
    static final int MAX_POUR = 16, RUN_TICKS = 3;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public FuseTrail(Properties props) {
        super(props);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        if (!level.isClientSide && besideFire(level, pos)) level.scheduleTick(pos, this, RUN_TICKS);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && besideFire(level, pos)) level.scheduleTick(pos, this, RUN_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        burn(level, pos);
    }

    @Override
    public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction face) { return true; }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) { return 300; }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) { return 60; }

    static boolean besideFire(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).is(BlockTags.FIRE) || level.getFluidState(n).is(FluidTags.LAVA)) return true;
        }
        return false;
    }

    /** This cell of the line flames, and the line beside it (a step up or down too) catches next. */
    public static void burn(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(CrimeItems.ETHANOL_TRAIL.get())) return;
        level.setBlock(pos, BaseFireBlock.getState(level, pos), 11);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos n = pos.relative(d).above(dy);
                if (level.getBlockState(n).is(CrimeItems.ETHANOL_TRAIL.get())) level.scheduleTick(n, CrimeItems.ETHANOL_TRAIL.get(), RUN_TICKS);
            }
        }
    }

    /** Pours the line from the top of {@code on}, heading {@code dir}; returns how many blocks it laid. */
    public static int pour(ServerLevel level, ServerPlayer by, BlockPos on, Direction dir) {
        BlockState trail = CrimeItems.ETHANOL_TRAIL.get().defaultBlockState();
        BlockPos cell = on.above();
        int laid = 0;
        while (laid < MAX_POUR && cell != null) {
            if (!open(level, cell, trail) || !Blasts.place(level, by, cell, trail)) break;
            laid++;
            BlockPos ahead = cell.relative(dir);
            cell = open(level, ahead, trail) ? ahead
                    : level.getBlockState(cell.above()).isAir() && open(level, ahead.above(), trail) ? ahead.above()
                    : open(level, ahead.below(), trail) ? ahead.below() : null;
        }
        if (laid > 0) level.playSound(null, on, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.2F);
        return laid;
    }

    private static boolean open(ServerLevel level, BlockPos cell, BlockState trail) {
        BlockState there = level.getBlockState(cell);
        return (there.isAir() || there.canBeReplaced() && there.getFluidState().isEmpty()) && !there.is(trail.getBlock())
                && trail.canSurvive(level, cell);
    }

    /** The pour itself, on the game bus. */
    public static final class Pouring {
        /** The tick a player poured, so the bucket's own use that follows the click places no ethanol source. */
        private final Map<UUID, Long> poured = new HashMap<>();

        @SubscribeEvent
        public void onPour(PlayerInteractEvent.RightClickBlock e) {
            if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
            ServerPlayer p = (ServerPlayer) e.getEntity();
            ItemStack held = e.getItemStack();
            if (!p.isShiftKeyDown() || e.getFace() != Direction.UP || !held.is(CrimeItems.ETHANOL) || !ExileSkills.has(p, PERK)) return;
            if (pour(level, p, e.getPos(), p.getDirection()) == 0) return;
            poured.put(p.getUUID(), level.getGameTime());
            if (!p.getAbilities().instabuild) p.setItemInHand(e.getHand(), ItemUtils.createFilledResult(held, p, new ItemStack(Items.BUCKET)));
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }

        @SubscribeEvent
        public void onBucket(PlayerInteractEvent.RightClickItem e) {
            if (e.getLevel().isClientSide) return;
            Long at = poured.get(e.getEntity().getUUID());
            if (at == null || at != e.getLevel().getGameTime()) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }

        @SubscribeEvent
        public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { poured.remove(e.getEntity().getUUID()); }
    }
}
