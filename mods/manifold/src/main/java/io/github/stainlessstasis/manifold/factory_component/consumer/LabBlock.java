package io.github.stainlessstasis.manifold.factory_component.consumer;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;
import org.jetbrains.annotations.NotNull;

/**
 * The lab (#1145): a consumer that eats research kits from a lane at its face and feeds the world's research
 * ({@code research.ManifoldResearch}), loaded or not. It shares the consumer's block entity; the block marks it a lab.
 * Its model is the consumer's until the lab is drawn.
 */
public class LabBlock extends ConsumerBlock {
    private static final MapCodec<LabBlock> CODEC = simpleCodec(LabBlock::new);

    public LabBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected @NotNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
}
