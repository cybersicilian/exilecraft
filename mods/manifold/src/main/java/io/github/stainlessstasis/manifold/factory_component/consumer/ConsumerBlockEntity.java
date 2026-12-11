package io.github.stainlessstasis.manifold.factory_component.consumer;

import io.github.stainlessstasis.manifold.factory.FactoryLinking;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.FactoryBlockEntity;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

public class ConsumerBlockEntity extends FactoryBlockEntity<Consumer> {
    private static final int CAPACITY = 8;
    private static final int PROCESS_TIME_TICKS = 0;
    /** A lab holds a few kits and spends a second on each (#1145). */
    private static final int LAB_CAPACITY = 4, LAB_TICKS = 20;

    private Consumer consumer;
    private @Nullable LabItemHandler labHandler;

    public ConsumerBlockEntity(BlockPos pos, BlockState state) {
        super(ManifoldBlockEntities.CONSUMER.get(), pos, state);
    }

    public ConsumerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;

        FactoryNetwork network = FactoryNetwork.get(serverLevel);
        boolean lab = getBlockState().getBlock() instanceof LabBlock;
        GlobalPos selfPos = GlobalPos.of(serverLevel.dimension(), getBlockPos());
        consumer = network.getOrCreateConsumer(selfPos,
                () -> lab ? new Consumer(LAB_CAPACITY, LAB_TICKS, true) : new Consumer(CAPACITY, PROCESS_TIME_TICKS));
        consumer.setLab(lab);
        consumer.setInputDirection(getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
        labHandler = lab ? new LabItemHandler(() -> consumer, this::setChanged,
                network.getAdapters().flowsAt(selfPos, serverLevel::getGameTime)) : null;

        FactoryLinking.relinkNeighbors(serverLevel, getBlockPos());
    }

    /** A lab's item edge for {@code Capabilities.ItemHandler.BLOCK} (#1145); null for a plain consumer, on the client and before load. */
    public @Nullable LabItemHandler getLabItemHandler() {
        return labHandler;
    }

    @Override
    public Consumer getFactoryComponent() {
        return consumer;
    }
}

