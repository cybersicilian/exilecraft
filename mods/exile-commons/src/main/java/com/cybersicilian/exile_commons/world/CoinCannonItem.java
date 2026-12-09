package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Coin Cannon: shoots money. Each shot fires one bead, from a bead stack in the off hand when there is one else the smallest bead the purse holds. The gem sets the damage,
 * and the bead is spent, so the cannon is a sink that pulls the price level down as it is used.
 */
public class CoinCannonItem extends Item {
    static final int COOLDOWN_TICKS = 5;
    static final float VELOCITY = 2.6F;
    static final float SPREAD = 2.0F;

    public CoinCannonItem(Properties properties) {
        super(properties);
    }

    /** Damage of a bead of this gem: a garnet is a pebble, a diamond a cannonball. */
    public static float damage(Coins.Kind kind) {
        return switch (kind) {
            case GARNET -> 3.0F;
            case TOPAZ -> 6.0F;
            case SAPPHIRE -> 10.0F;
            case DIAMOND -> 16.0F;
        };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack cannon = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(cannon);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.consume(cannon);
        ItemStack coin = takeCoin(sp);
        if (coin.isEmpty()) {
            Cue.no(sp, Why.EMPTY);
            return InteractionResultHolder.fail(cannon);
        }
        CoinShot shot = new CoinShot(level, sp, coin);
        shot.shootFromRotation(sp, sp.getXRot(), sp.getYRot(), 0.0F, VELOCITY, SPREAD);
        level.addFreshEntity(shot);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.9F,
                0.7F + sp.getRandom().nextFloat() * 0.2F);
        sp.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        cannon.hurtAndBreak(1, sp, EquipmentSlot.MAINHAND);
        return InteractionResultHolder.consume(cannon);
    }

    /** One coin out of the off hand's stack, else the smallest coin in the purse; empty when there is none. */
    static ItemStack takeCoin(ServerPlayer player) {
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof CoinItem) return off.split(1);
        long[] counts = Coins.split(Purse.balance(player));
        for (Coins.Kind kind : Coins.Kind.values()) {
            if (counts[kind.ordinal()] > 0 && Purse.take(player, kind.value)) return new ItemStack(CommonsRegistries.coin(kind));
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.exile_commons.coin_cannon.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
