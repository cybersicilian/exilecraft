package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.alchemy.AlchemyStock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A planted chime lily (#3003): a flower on soil, in {@code #exile_frontier:holds_tune}, so the ground it roots in holds
 * against the Dissonance's front ({@link SourSpread}). It has no item of its own: the bulb is
 * {@code exile_core:chime_lily}, planted by {@link SourGround}'s use handler and given back by its loot table.
 */
public class ChimeLilyBlock extends FlowerBlock {
    public ChimeLilyBlock(Holder<MobEffect> effect, float seconds, Properties properties) {
        super(effect, seconds, properties);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(AlchemyStock.CHIME_LILY.get());
    }
}
