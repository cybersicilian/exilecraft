package io.github.stainlessstasis.manifold.factory_component.generator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.AbstractDirectionalFactoryBlock;
import io.github.stainlessstasis.manifold.item.power_link.PowerLinkItem;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

public class GeneratorBlock extends AbstractDirectionalFactoryBlock {
    private static final VoxelShape VISUAL_SHAPE = Shapes.box(-0.125, 0.0, -0.125, 1.125, 1.25, 1.125);
    private static final VoxelShape COLLISION_SHAPE = Shapes.block();

    public static final MapCodec<GeneratorBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("generator_type").forGetter(GeneratorBlock::getGeneratorType),
                    Codec.DOUBLE.fieldOf("power_rate").forGetter(GeneratorBlock::getPowerRate),
                    propertiesCodec()
            ).apply(instance, (generatorType, powerRate, properties) ->
                    new GeneratorBlock(properties, generatorType, powerRate))
    );

    private final ResourceLocation generatorType;
    private final double powerRate;

    public GeneratorBlock(Properties properties, ResourceLocation generatorType, double powerRate) {
        super(properties);
        this.generatorType = generatorType;
        this.powerRate = powerRate;
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public ResourceLocation getGeneratorType() {
        return generatorType;
    }

    public double getPowerRate() {
        return powerRate;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new GeneratorBlockEntity(ManifoldBlockEntities.GENERATOR.get(), pos, state);
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull Player player, @NotNull BlockHitResult hitResult) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof GeneratorBlockEntity generatorBE)) {
            return InteractionResult.PASS;
        }

        if (player.getMainHandItem().getItem() instanceof PowerLinkItem) {
            return InteractionResult.PASS;
        }

        io.github.stainlessstasis.manifold.port.MenuDataProvider.open(player, generatorBE);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void notifyNeighborChanged(BlockEntity blockEntity, ServerLevel level) {}

    @Override
    protected void affectNeighborsAfterRemoval(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        FactoryNetwork network = FactoryNetwork.get(level);
        GlobalPos globalPos = GlobalPos.of(level.dimension(), pos);
        var buffer = network.getGenerator(globalPos);
        network.removeGenerator(globalPos);
        if (this instanceof io.github.stainlessstasis.manifold.multiblock.Multiblock<?>
                && buffer != null && buffer.getHeldCount() > 0) {
            var id = buffer.getHeldItemId();
            if (id != null) {
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
                int returned = buffer.tryExtractHeld(buffer.getHeldCount());
                popResource(level, pos, new net.minecraft.world.item.ItemStack(item, returned));
            }
        }
        network.getPowerGrid().unregisterProducer(globalPos);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(@NotNull Level level, @NotNull BlockState blockState, @NotNull BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        return type == ManifoldBlockEntities.GENERATOR.get()
                ? (unused, pos, state, be) -> GeneratorBlockEntity.serverTick(serverLevel, pos, state, (GeneratorBlockEntity) be)
                : null;
    }

    @Override
    protected @NotNull VoxelShape getShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return VISUAL_SHAPE;
    }

    @Override
    protected @NotNull VoxelShape getCollisionShape(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos, @NotNull CollisionContext context) {
        return COLLISION_SHAPE;
    }
}