package com.cybersicilian.exile_core.body.continence;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Night soil: what going leaves (Design tab: Climate, soil and living things, manure restores the soil). Spread on a
 * crop it works as half a bone meal (each use has {@link #STRENGTH} odds of a growth step, through vanilla's bone meal
 * so other mods' hooks still fire); in a composter it is a sure layer. It is also a nitrogen and phosphorus source for
 * the soil under the crop (#2501: {@code soil/SoilFertility}, amounts in {@code data/exile_core/exile/soil/default.json}).
 */
public final class NightSoilItem extends Item {
    static final double STRENGTH = 0.5;

    public NightSoilItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BonemealableBlock b) || !b.isValidBonemealTarget(level, pos, state)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack stack = ctx.getItemInHand();
            boolean grew = level.random.nextDouble() < STRENGTH
                    && BoneMealItem.applyBonemeal(stack, level, pos, ctx.getPlayer());   // shrinks the stack itself
            if (!grew) stack.shrink(1);
            level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
