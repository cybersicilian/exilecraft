package com.cybersicilian.exile_wilderness.block.mushroom;

import com.cybersicilian.exile.rules.mushroom.Species;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A mushroom cap left on a sheet of paper (#1776). Left out through a night it drops its spores, and the print on the
 * paper shows their colour: lift the cap and you have it named. Set down with the cap in the main hand and paper in the
 * other, on any flat top.
 */
public class SporePaperBlock extends Block {
    /** The species that leave a print, as a block property. */
    public enum Cap implements net.minecraft.util.StringRepresentable {
        CHANTERELLE, OYSTER, PUFFBALL, INK_CAP, DEATH_CAP;

        public Species species() { return Species.valueOf(name()); }

        static Cap of(Species s) { return s == null || s.print() == null ? null : valueOf(s.name()); }

        @Override
        public String getSerializedName() { return species().id(); }
    }

    public static final EnumProperty<Cap> CAP = EnumProperty.create("cap", Cap.class);
    /** 0 just laid, 1 the night has come, 2 printed. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
    private static final int LOOK = 100;
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 1, 15);

    public SporePaperBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CAP, Cap.CHANTERELLE).setValue(STAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAP, STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportCenter(level, pos.below(), net.minecraft.core.Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.core.Direction dir, BlockState neighbour,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos from) {
        if (canSurvive(state, level, pos)) return state;
        if (level instanceof ServerLevel server) drop(state, server, pos);
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        level.scheduleTick(pos, this, LOOK);
    }

    /** Dark here, then light again: the local sun's night, not the world clock's. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int dark = LocalSky.darkenAt(level, pos.getX(), pos.getZ());
        boolean night = dark < 0 ? level.isNight() : dark >= 4;
        BlockState now = step(state, night);
        if (now != state) level.setBlock(pos, now, Block.UPDATE_CLIENTS);
        if (now.getValue(STAGE) < 2) level.scheduleTick(pos, this, LOOK);
    }

    /** One look: it is night, or it is not. */
    public static BlockState step(BlockState state, boolean night) {
        int stage = state.getValue(STAGE);
        return stage == 0 && night ? state.setValue(STAGE, 1) : stage == 1 && !night ? state.setValue(STAGE, 2) : state;
    }

    private static ItemStack cap(BlockState state) {
        Species species = state.getValue(CAP).species();
        ItemStack cap = new ItemStack(WildMushrooms.item(species));
        if (state.getValue(STAGE) == 2) {
            cap.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_wilderness." + species.id() + ".known"));
        }
        return cap;
    }

    private static void drop(BlockState state, ServerLevel level, BlockPos pos) {
        popResource(level, pos, cap(state));
        popResource(level, pos, new ItemStack(Items.PAPER));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && !player.hasInfiniteMaterials()) drop(state, server, pos);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Lifting the cap: the print's colour in words, and the cap back, named if it printed. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            drop(state, server, pos);
            server.removeBlock(pos, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A cap in the main hand and paper in the other, used on a flat top, lays the cap on the paper. */
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || e.getFace() != net.minecraft.core.Direction.UP) return;
        Player player = e.getEntity();
        Cap cap = Cap.of(WildMushrooms.species(e.getItemStack()));
        if (cap == null || !player.getOffhandItem().is(Items.PAPER)) return;
        Level level = e.getLevel();
        BlockPos at = e.getPos().above();
        SporePaperBlock block = WildMushrooms.SPORE_PAPER.get();
        BlockState state = block.defaultBlockState().setValue(CAP, cap);
        if (!level.getBlockState(at).isAir() || !state.canSurvive(level, at) || !player.mayBuild()) return;
        if (!level.isClientSide) {
            level.setBlock(at, state, Block.UPDATE_ALL);
            if (!player.hasInfiniteMaterials()) {
                e.getItemStack().shrink(1);
                player.getOffhandItem().shrink(1);
            }
        }
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        e.setCanceled(true);
    }
}
