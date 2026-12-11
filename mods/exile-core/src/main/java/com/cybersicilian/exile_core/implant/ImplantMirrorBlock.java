package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.MirrorFace;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A standing mirror (#2967): the take-off surface for implants, no menu. The player's reflection fills the glass
 * ({@link MirrorFace}); using the mirror on a part of it names what is fitted there and how strong it works at that
 * part's health, and sneak-using it on a part takes that part's last implant out into the player's inventory. Using it
 * anywhere but the glass names the whole body, as {@code /exile implant list} does.
 */
public final class ImplantMirrorBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<ImplantMirrorBlock> CODEC = simpleCodec(ImplantMirrorBlock::new);
    /** The glass, in sixteenths across the block's width and height (the frame is the pixel round it). */
    static final double GLASS_FROM = 2, GLASS_TO = 14, GLASS_BOTTOM = 1, GLASS_TOP = 15;
    private static final VoxelShape ALONG_X = Block.box(1, 0, 7, 15, 16, 9);
    private static final VoxelShape ALONG_Z = Block.box(7, 0, 1, 9, 16, 15);

    public ImplantMirrorBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    /** The glass faces whoever places it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        Direction facing = state.getValue(FACING);
        if (hit.getDirection() != facing) {
            body(sp);
            return InteractionResult.CONSUME;
        }
        BodyPart part = partAt(facing, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (sp.isSecondaryUseActive()) takeOut(sp, pos, part);
        else show(sp, part);
        return InteractionResult.CONSUME;
    }

    /** The part the reflection shows where {@code local} (0 to 1 inside the block) lies on the glass. */
    static BodyPart partAt(Direction facing, Vec3 local) {
        Direction right = facing.getCounterClockWise();   // the viewer's right, looking into the glass
        double across = right.getAxis() == Direction.Axis.X ? local.x : local.z;
        if (right.getAxisDirection() == Direction.AxisDirection.NEGATIVE) across = 1 - across;
        double u = (across * 16 - GLASS_FROM) / (GLASS_TO - GLASS_FROM);
        double v = (local.y * 16 - GLASS_BOTTOM) / (GLASS_TOP - GLASS_BOTTOM);
        return MirrorFace.partAt(u, v);
    }

    private static void show(ServerPlayer player, BodyPart part) {
        List<Component> lines = ImplantCommand.entries(player, part, ExileBody.health(player), ImplantSettings.rules());
        if (lines.isEmpty()) {
            player.displayClientMessage(Component.translatable("exile_core.implant.nothing_there", ExileBody.name(part)), true);
            return;
        }
        MutableComponent all = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) all.append(" · ");
            all.append(lines.get(i));
        }
        player.displayClientMessage(all, true);
    }

    private static void takeOut(ServerPlayer player, BlockPos pos, BodyPart part) {
        ItemStack back = ImplantCommand.takeOut(player, part, 0);
        if (back.isEmpty()) {
            Cue.no(player, pos, Why.EMPTY);   // nothing fitted in that part
            return;
        }
        Cue.done(player.serverLevel(), pos);
        player.displayClientMessage(Component.translatable("exile_core.implant.removed", back.getHoverName(), ExileBody.name(part)), true);
    }

    private static void body(ServerPlayer player) {
        List<Component> lines = new ArrayList<>();
        BodyHealth health = ExileBody.health(player);
        for (BodyPart part : BodyPart.values()) lines.addAll(ImplantCommand.entries(player, part, health, ImplantSettings.rules()));
        if (lines.isEmpty()) lines.add(Component.translatable("exile_core.implant.list.none"));
        lines.forEach(player::sendSystemMessage);
    }
}
