package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import io.github.stainlessstasis.manifold.port.MenuDataProvider;
import io.github.stainlessstasis.manifold.factory_component.producer.ProducerBlock;
import io.github.stainlessstasis.manifold.item.power_link.PowerLinkItem;
import io.github.stainlessstasis.manifold.multiblock.Multiblock;
import io.github.stainlessstasis.manifold.multiblock.MultiblockShape;
import io.github.stainlessstasis.satiscraftory.registry.block.MultiblockUnfilledSets;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import io.github.stainlessstasis.manifold.util.Cues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
     * A miner goes on ground worth mining (#1271): its scanner reads the column under the drill. Lean ground is refused
     * with a knock where it would stand; ground another miner reads, with the knock and a puff at that miner. No words
     * (docs/feedback.md): the miner's panel shows what the ground holds once it stands.
     */
    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        Level level = context.getLevel();
        BlockPos drill = MinerBlockEntity.drillHead(context.getClickedPos(), state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        Player player = level.isClientSide() ? null : context.getPlayer();
        if (!GroundScan.scan(level, drill).minable()) {
            if (player != null) Cues.no(player, context.getClickedPos());
            return null;
        }
        BlockPos other = minerReadingNear(level, drill);
        if (other != null) {
            if (player != null) {
                Cues.no(player, context.getClickedPos());
                Cues.mark(player, other);
            }
            return null;
        }
        return state;
    }

    /**
     * Placed: the chime, and a brass dial over the miner filled to its pace's share of the cap, the mined ore in its
     * face (scanned as the miner loaded).
     */
    @Override
    public void setPlacedBy(@NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState state,
                            @Nullable LivingEntity placer, @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel) || !(placer instanceof Player player)) return;
        if (!(level.getBlockEntity(pos) instanceof MinerBlockEntity miner)) return;
        Cues.done(level, pos);
        ResourceLocation ore = miner.getOreBlockId();
        ItemStack face = ore == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.BLOCK.get(ore).asItem());
        Cues.glance(player, pos, "FILL", OreRichness.rateShare(miner.getOreCount()), face);
    }

    /** A loaded miner whose column overlaps the one centred on {@code drill}, or null: one miner to a patch of ground. */
    private static @Nullable BlockPos minerReadingNear(Level level, BlockPos drill) {
        int reach = 2 * GroundScan.RADIUS + 1;
        for (int cx = SectionPos.blockToSectionCoord(drill.getX() - reach - 8); cx <= SectionPos.blockToSectionCoord(drill.getX() + reach + 8); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(drill.getZ() - reach - 8); cz <= SectionPos.blockToSectionCoord(drill.getZ() + reach + 8); cz++) {
                if (!level.hasChunk(cx, cz) || !(level.getChunk(cx, cz) instanceof LevelChunk chunk)) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof MinerBlockEntity other)) continue;
                    BlockPos head = other.drillHead();
                    if (Math.abs(head.getX() - drill.getX()) < reach && Math.abs(head.getZ() - drill.getZ()) < reach) return other.getBlockPos();
                }
            }
        }
        return null;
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

        // The ore is picked on the panel (#1271): its sample windows and selector knob (MinerScreen).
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