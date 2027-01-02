package com.cybersicilian.exile_core.explosive;

import com.cybersicilian.exile_core.api.OffhandUse;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** A length of treated cord. Use the native ignition action and spend one second of cord per lighting. */
public final class SlowMatch extends FlintAndSteelItem implements OffhandUse.Tool {
    @Override
    public String offhandNote() { return "exile_core.ledger.offhand.match"; }

    public SlowMatch(Properties properties) { super(properties); }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!(holder instanceof ServerPlayer player) || !(level instanceof ServerLevel server)
                || player.tickCount % 10 != 0 || player.getMainHandItem() != stack && player.getOffhandItem() != stack) return;
        var tip = player.getEyePosition().add(player.getLookAngle().scale(.5)).add(0, -.3, 0);
        server.sendParticles(ParticleTypes.SMALL_FLAME, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.SMOKE, tip.x, tip.y, tip.z, 1, 0, 0, 0, .01);
        if (player.tickCount % 20 == 0) burn(player, stack);
    }

    private static void burn(ServerPlayer player, ItemStack stack) {
        if (player.getAbilities().instabuild) return;
        if (stack.getDamageValue() + 1 >= stack.getMaxDamage()) stack.shrink(1);
        else stack.setDamageValue(stack.getDamageValue() + 1);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!state.is(Blocks.TNT)) return super.useOn(context);
        if (context.getPlayer() instanceof ServerPlayer p) {
            state.onCaughtFire(level, pos, context.getClickedFace(), p);
            if (level.getBlockState(pos).is(Blocks.TNT)) level.removeBlock(pos, false);
            burn(p, context.getItemInHand());
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
