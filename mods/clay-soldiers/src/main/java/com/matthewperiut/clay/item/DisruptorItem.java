package com.matthewperiut.clay.item;

import com.matthewperiut.clay.entity.horse.HorseDollEntity;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kills the clay soldiers and horses within 16 blocks (they drop their dolls): the user's own soldiers and unowned
 * ones, never another player's (Friendsgiving port; upstream swept every soldier, and broke every clay block in range
 * when there were none). Clay and terracotta disruptors wear out (32 and 128 uses); the obsidian one never does.
 */
public class DisruptorItem extends Item {
    private static final int RANGE = 16;
    private static final int COOLDOWN_TICKS = 20;
    private final boolean unlimited;

    public DisruptorItem(Properties properties, boolean unlimited) {
        super(properties);
        this.unlimited = unlimited;
    }

    public boolean unlimited() {
        return unlimited;
    }

    /**
     * Kills the clay creatures around {@code centre} that {@code user} may sweep (null: a dispenser, which sweeps only
     * unowned ones); true when there was at least one.
     */
    public static boolean killClayEntities(Level level, Vec3 centre, @Nullable UUID user) {
        AABB area = new AABB(centre, centre).inflate(RANGE);
        boolean found = false;
        for (Entity entity : level.getEntities((Entity) null, area, e -> sweepable(e, user))) {
            entity.kill();
            found = true;
        }
        return found;
    }

    private static boolean sweepable(Entity e, @Nullable UUID user) {
        if (e instanceof HorseDollEntity) {
            return true;
        }
        return e instanceof SoldierDollEntity soldier && (!soldier.isOwned() || soldier.getOwnerUUID().equals(user));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        if (killClayEntities(level, player.position(), player.getUUID())) {
            if (!unlimited) {
                stack.hurtAndBreak(1, server, player instanceof ServerPlayer sp ? sp : null, item -> { });
            }
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.clay.disruptor.range").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
