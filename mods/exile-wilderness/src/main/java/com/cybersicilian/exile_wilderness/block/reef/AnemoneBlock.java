package com.cybersicilian.exile_wilderness.block.reef;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** An anemone: hosts a clownfish, and takes another in time when its own is gone. */
public final class AnemoneBlock extends ReefGrowthBlock {
    private static final int CLOWNFISH = new TropicalFish.Variant(TropicalFish.Pattern.KOB, DyeColor.ORANGE, DyeColor.WHITE).getPackedId();

    public AnemoneBlock(Properties properties) { super(properties); }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(WATERLOGGED) && random.nextInt(12) == 0
                && level.getEntitiesOfClass(TropicalFish.class, new AABB(pos).inflate(8)).isEmpty()) {
            host(level, pos);
        }
    }

    public static void host(ServerLevelAccessor level, BlockPos pos) {
        TropicalFish fish = EntityType.TROPICAL_FISH.create(level.getLevel());
        if (fish == null) {
            return;
        }
        CompoundTag tag = fish.saveWithoutId(new CompoundTag());
        tag.putInt("Variant", CLOWNFISH);
        fish.load(tag);
        fish.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0, 0);
        fish.setPersistenceRequired();
        level.addFreshEntity(fish);
    }
}
