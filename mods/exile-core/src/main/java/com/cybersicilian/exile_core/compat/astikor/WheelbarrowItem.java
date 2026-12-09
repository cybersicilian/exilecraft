package com.cybersicilian.exile_core.compat.astikor;

import com.jusipat.astikorcartsredux.AstikorCartsRedux;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A wheelbarrow to set down: used on the ground, it stands there with its nose away from you. Its wood is on the stack. */
public final class WheelbarrowItem extends Item {
    public WheelbarrowItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.exile_core.wheelbarrow.of",
                Component.translatable("exile_core.wood." + Wheelbarrows.wood(stack).name()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        WheelbarrowEntity barrow = Wheelbarrows.ENTITY.get().create(level);
        if (barrow == null) return InteractionResult.FAIL;
        Vec3 at = context.getClickLocation();
        barrow.setWoodType(Wheelbarrows.wood(stack));
        barrow.moveTo(at.x, at.y, at.z, player == null ? 0.0F : player.getYRot(), 0.0F);
        if (!level.noCollision(barrow, barrow.getBoundingBox().inflate(0.1, -0.1, 0.1))) return InteractionResult.FAIL;
        if (!level.isClientSide()) {
            level.addFreshEntity(barrow);
            level.playSound(null, at.x, at.y, at.z, AstikorCartsRedux.PLACE_SOUND.value(), SoundSource.BLOCKS, 0.75F, 0.9F);
        }
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
