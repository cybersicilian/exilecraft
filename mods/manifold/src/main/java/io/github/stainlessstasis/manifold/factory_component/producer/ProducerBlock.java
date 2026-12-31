package io.github.stainlessstasis.manifold.factory_component.producer;

import io.github.stainlessstasis.manifold.util.Cues;

import io.github.stainlessstasis.manifold.factory_component.AbstractDirectionalFactoryBlock;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.item.power_link.PowerLinkItem;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

public class ProducerBlock extends AbstractDirectionalFactoryBlock {
    public static final MapCodec<ProducerBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.LONG.fieldOf("interval_ticks").forGetter(ProducerBlock::getIntervalTicks),
                    propertiesCodec()
            ).apply(instance, (intervalTicks, properties) -> new ProducerBlock(properties, intervalTicks))
    );

    private final long intervalTicks;

    public ProducerBlock(Properties properties, long intervalTicks) {
        super(properties);
        this.intervalTicks = intervalTicks;
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public long getIntervalTicks() {
        return intervalTicks;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new ProducerBlockEntity(ManifoldBlockEntities.PRODUCER.get(), pos, state);
    }

    @Override
    protected void notifyNeighborChanged(BlockEntity blockEntity, ServerLevel level) {
        if (blockEntity instanceof ProducerBlockEntity producerBE) producerBE.onNeighborChanged();
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        FactoryNetwork network = FactoryNetwork.get(level);
        GlobalPos globalPos = GlobalPos.of(level.dimension(), pos);
        var buffer = network.getProducer(globalPos);
        network.removeProducer(globalPos);
        if (this instanceof io.github.stainlessstasis.manifold.multiblock.Multiblock<?>
                && buffer != null && buffer.getBufferedCount() > 0) {
            var id = buffer.getItemId();
            if (id != null) {
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
                buffer.setActive(false);
                int returned = buffer.tryExtractBuffered(buffer.getBufferedCount());
                popResource(level, pos, new net.minecraft.world.item.ItemStack(item, returned));
            }
        }
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hitResult) {
        //noinspection DataFlowIssue - gamemode is nullable but should not be null here
        if (!(level instanceof ServerLevel serverLevel) || !player.isCreative()) return InteractionResult.PASS;

        GlobalPos globalPos = GlobalPos.of(level.dimension(), pos);
        Producer producer = FactoryNetwork.get(serverLevel).getProducer(globalPos);
        if (producer == null) return InteractionResult.PASS;

        ItemStack heldItem = player.getMainHandItem();

        if (heldItem.getItem() instanceof PowerLinkItem) {
            return InteractionResult.PASS;
        }

        if (heldItem.isEmpty()) {
            if (player.isCrouching()) {
                producer.setInterval(producer.getInterval() - 1);
            } else {
                producer.setInterval(producer.getInterval() + 1);
            }
            Cues.stepped(player, (int) producer.getInterval()); // creative tuning: the click's pitch steps with it
            return InteractionResult.SUCCESS;
        } else {
            Item item = heldItem.getItem();
            producer.setItemId(item);
            Cues.stepped(player, 0);
        }

        return InteractionResult.PASS;
    }
}