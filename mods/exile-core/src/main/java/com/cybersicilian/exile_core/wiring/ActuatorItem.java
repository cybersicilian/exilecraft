package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The actuator (#3388): use it on a plain block to set it in ({@link Actuators}). From then on the block steps aside
 * while a signal wire beside it is lit. One actuator a block; the wire cutters take it back out.
 */
public final class ActuatorItem extends Item {
    public ActuatorItem(Properties props) { super(props); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ServerPlayer player = ctx.getPlayer() instanceof ServerPlayer sp ? sp : null;
        if (!Actuators.fits(level.getBlockState(pos), level, pos)) {
            if (player != null) Cue.no(player, pos, Why.WRONG_TOOL);   // a machine, a wire or bedrock takes none
            return InteractionResult.FAIL;
        }
        if (!Actuators.get(sl).add(pos)) {
            if (player != null) Cue.no(player, pos, Why.FULL);   // it has one already
            return InteractionResult.FAIL;
        }
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 1.6f);
        Actuators.settle(sl, pos);
        return InteractionResult.CONSUME;
    }
}
