package io.github.stainlessstasis.satiscraftory.factory_component.power_pole;

import com.mojang.serialization.MapCodec;
import io.github.stainlessstasis.manifold.multiblock.MultiblockShape;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Exilecraft (#1351): the steel transmission tower, the power pole's long-span kin. Twice the pole's height and half its
 * connections; a cable between two towers may span {@link PowerTowerBlockEntity#CABLE_SPAN} blocks.
 */
public class PowerTowerBlock extends PowerPoleBlock {
    public static final MultiblockShape MULTIBLOCK_SHAPE = new MultiblockShape(1, 1, 8, new BlockPos(0, 0, 0));
    public static final MapCodec<PowerTowerBlock> CODEC = simpleCodec(PowerTowerBlock::new);

    public PowerTowerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MultiblockShape getMultiblockShape() {
        return MULTIBLOCK_SHAPE;
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new PowerTowerBlockEntity(SCBlockEntities.POWER_TOWER.get(), pos, state);
    }
}
