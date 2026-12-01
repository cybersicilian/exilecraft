package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import io.github.stainlessstasis.manifold.port.MenuDataProvider;
import io.github.stainlessstasis.manifold.factory_component.producer.ProducerBlock;
import io.github.stainlessstasis.manifold.item.power_link.PowerLinkItem;
import io.github.stainlessstasis.manifold.multiblock.Multiblock;
import io.github.stainlessstasis.manifold.multiblock.MultiblockShape;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.registry.block.MultiblockUnfilledSets;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import io.github.stainlessstasis.manifold.util.MessageUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class MinerBlock extends ProducerBlock implements Multiblock<MinerBlock> {
    public static final MultiblockShape MULTIBLOCK_SHAPE = new MultiblockShape(3, 7, 8, new BlockPos(1, 0, 0), MultiblockUnfilledSets.MINER);

    public MinerBlock(Properties properties, long intervalTicks) {
        super(properties, intervalTicks);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState blockState, @NotNull BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        return type == SCBlockEntities.MINER.get()
                ? (unused, pos, state, be) -> MinerBlockEntity.serverTick(serverLevel, pos, state, (MinerBlockEntity) be)
                : null;
    }

    /**
     * A miner goes on ground worth mining (#1271): its scanner reads the column under the drill, and lean ground or a
     * column another miner already reads is refused with the count, so the player moves on rather than guesses.
     */
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        Level level = context.getLevel();
        BlockPos drill = MinerBlockEntity.drillHead(context.getClickedPos(), state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        GroundScan.Result scan = GroundScan.scan(level, drill);
        if (!scan.minable()) {
            MessageUtil.warnPlayer(context, Satiscraftory.MODID + ".miner.too_lean", scan.mostOre(), OreRichness.MIN_ORE);
            return null;
        }
        if (minerReadingNear(level, drill)) {
            MessageUtil.warnPlayer(context, Satiscraftory.MODID + ".miner.ground_taken");
            return null;
        }
        return state;
    }

    /** Tells the placer what the scan found and what it is worth (scanned as the miner loaded). */
    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                            @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel) || !(placer instanceof Player player)) return;
        if (level.getBlockEntity(pos) instanceof MinerBlockEntity miner) player.displayClientMessage(oreLine(miner), true);
    }

    /**
     * The miner's pick, for the actionbar: "{@code <ore>: N ore, R/min (i of n)}", and a hint to switch when the
     * ground offers more than one kind; lean ground gives the too-lean line.
     */
    static Component oreLine(MinerBlockEntity miner) {
        String kind = miner.getOreKind();
        int ore = miner.getOreCount();
        if (kind == null) return Component.translatable(Satiscraftory.MODID + ".miner.too_lean", ore, OreRichness.MIN_ORE);
        List<String> offered = miner.offered();
        Component line = Component.translatable(Satiscraftory.MODID + ".miner.ore_choice", kind, ore,
                Math.round(OreRichness.itemsPerMinute(ore)), offered.indexOf(kind) + 1, offered.size());
        return offered.size() < 2 ? line
                : line.copy().append(Component.translatable(Satiscraftory.MODID + ".miner.switch_hint"));
    }

    /** Whether a loaded miner's column overlaps the one centred on {@code drill}: one miner to a patch of ground. */
    private static boolean minerReadingNear(Level level, BlockPos drill) {
        int reach = 2 * GroundScan.RADIUS + 1;
        for (int cx = SectionPos.blockToSectionCoord(drill.getX() - reach - 8); cx <= SectionPos.blockToSectionCoord(drill.getX() + reach + 8); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(drill.getZ() - reach - 8); cz <= SectionPos.blockToSectionCoord(drill.getZ() + reach + 8); cz++) {
                if (!level.hasChunk(cx, cz) || !(level.getChunk(cx, cz) instanceof LevelChunk chunk)) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof MinerBlockEntity other)) continue;
                    BlockPos head = other.drillHead();
                    if (Math.abs(head.getX() - drill.getX()) < reach && Math.abs(head.getZ() - drill.getZ()) < reach) return true;
                }
            }
        }
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new MinerBlockEntity(SCBlockEntities.MINER.get(), pos, state);
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(
            @NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
            @NotNull Player player, @NotNull BlockHitResult hitResult
    ) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof MinerBlockEntity minerBE)) {
            return InteractionResult.PASS;
        }

        if (player.getMainHandItem().getItem() instanceof PowerLinkItem) {
            return InteractionResult.PASS;
        }

        // Player picks the ore (#1271): sneak-use (an empty hand, so the block is used) moves to the next kind found.
        if (player.isSecondaryUseActive() && level instanceof ServerLevel serverLevel) {
            minerBE.cycleOre(serverLevel);
            player.displayClientMessage(oreLine(minerBE), true);
            return InteractionResult.CONSUME;
        }

        MenuDataProvider.open(player, minerBE); // 1.21.1 port: extra menu data goes through the opener
        return InteractionResult.CONSUME;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected float getShadeBrightness(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 1f;
    }

    @Override
    protected boolean propagatesSkylightDown(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return true;
    }

    @Override
    public MultiblockShape getMultiblockShape() {
        return MULTIBLOCK_SHAPE;
    }
}