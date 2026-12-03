package com.cybersicilian.exile_core.explosive;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A thrown charge: use lights and throws it; a dispenser throws it too. Its casing names it ("Sticky Powder Bomb") and
 * its fuse is on the tooltip; what it does is the lang file's {@code item_text.exile_core.<id>.does}.
 */
public final class ChargeItem extends Item implements ProjectileItem {
    private static final int COOLDOWN = 10;
    private final ChargeKind kind;

    public ChargeItem(ChargeKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public ChargeKind kind() {
        return kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS,
                0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
        if (!level.isClientSide) {
            ThrownCharge charge = new ThrownCharge(level, player, held);
            charge.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, ChargeTable.speed(kind), 1.0F);
            level.addFreshEntity(charge);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        player.awardStat(Stats.ITEM_USED.get(this));
        held.consume(1, player);
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide());
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        return new ThrownCharge(level, pos.x(), pos.y(), pos.z(), stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        Casing casing = Casing.of(stack);
        Component name = super.getName(stack);
        return casing == Casing.PLAIN ? name : Component.translatable("exile_core.explosive.cased." + casing.getSerializedName(), name);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Casing casing = Casing.of(stack);
        if (casing != Casing.PLAIN) {
            lines.add(Component.translatable("exile_core.explosive.casing." + casing.getSerializedName()).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("exile_core.explosive.fuse",
                String.format(Locale.ROOT, "%.1f", ChargeTable.fuse(kind) / 20.0)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
