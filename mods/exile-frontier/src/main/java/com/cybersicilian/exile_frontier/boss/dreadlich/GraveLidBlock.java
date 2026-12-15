package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A grave's lid in the Sepulchre (docs/bosses/28-dread-lich.md § Summon and arena, the lever; #3201): a stone slab in
 * the mouth of a pit that you can see move. It stands open (slid aside, {@link #STAGE} 0, nothing to stand on), slides
 * across in two steps, and is shut at {@link #SHUT}, a full block {@link GraveSet} reads as a closed lid. A hand's use
 * starts it shutting, and so does an item thrown onto it; a block set in an open lid's place shuts the grave at once
 * (the lever: the condition is the lid, never who shut it). How long the slide takes is the Lich's to say
 * ({@link DreadLichEntity#lidTicks}): quick in the Register, 1.5 seconds from the Roll, 1 second with eight players.
 * Only he opens one again.
 */
public class GraveLidBlock extends Block {
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public static final int SHUT = 3;
    /** The slide with no Lich near: half a second. */
    static final int REST_TICKS = 10;
    static final String S_CREAK = "entity.dread_lich.lid_creak", S_SLAM = "entity.dread_lich.lid_slam",
            S_OPEN = "entity.dread_lich.lid_open";

    public GraveLidBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE) == SHUT ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    /** An open lid gives way to a block set in the mouth: that block is the lid now. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return state.getValue(STAGE) != SHUT && !context.getItemInHand().is(asItem());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(STAGE) != 0) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) push(server, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Something fell on an open lid: a thrown item shuts it as a hand does. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (state.getValue(STAGE) == 0 && entity instanceof ItemEntity && level instanceof ServerLevel server) push(server, pos);
    }

    /** Starts an open lid sliding shut. False if there is no open lid at {@code pos}. */
    public static boolean push(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GraveLidBlock lid) || state.getValue(STAGE) != 0) return false;
        level.setBlock(pos, state.setValue(STAGE, 1), Block.UPDATE_ALL);
        level.scheduleTick(pos, lid, step(level, pos));
        BossSound.play(level, Vec3.atCenterOf(pos), S_CREAK, 2.0F, creak(pos));
        return true;
    }

    /** Slides a lid back open (the Lich's doing: the Roll Call, Borrowed Lids, a reset). */
    public static void open(ServerLevel level, BlockPos pos, boolean loud) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GraveLidBlock) || state.getValue(STAGE) == 0) return;
        level.setBlock(pos, state.setValue(STAGE, 0), Block.UPDATE_ALL);
        if (loud) BossSound.play(level, Vec3.atCenterOf(pos), S_OPEN, 2.5F, creak(pos));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int stage = state.getValue(STAGE);
        if (stage == 0 || stage == SHUT) return;
        level.setBlock(pos, state.setValue(STAGE, stage + 1), Block.UPDATE_ALL);
        if (stage + 1 < SHUT) level.scheduleTick(pos, this, step(level, pos));
        else BossSound.play(level, Vec3.atCenterOf(pos), S_SLAM, 2.5F, creak(pos));
    }

    /** Ticks between a lid's two steps: half the slide the nearest Lich allows. */
    private static int step(ServerLevel level, BlockPos pos) {
        int slide = REST_TICKS;
        for (DreadLichEntity lich : level.getEntitiesOfClass(DreadLichEntity.class, new AABB(pos).inflate(DreadLichEntity.PRESENT))) {
            slide = lich.lidTicks();
        }
        return Math.max(1, slide / 2);
    }

    /** Each lid has its own creak, so the ear tells which is moving: a pitch from where it lies. */
    static float creak(BlockPos pos) {
        return 0.6F + 0.1F * Math.floorMod(pos.getX() * 3 + pos.getZ() * 7, 9);
    }
}
