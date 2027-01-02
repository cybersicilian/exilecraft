package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Hot metal needs tongs (Ian, 2026-12-11, #2851): holding a piece at glowing heat ({@link WorkpieceBlock#GLOW_AT},
 * 550 °C) bare-handed sets you briefly alight. Tongs ({@link Forge#TONGS}, anything in {@code #exile_tinkers:forging/tongs})
 * in the other hand hold it safely, so the main loop is metal in the main hand and tongs in the off hand. Creative and
 * spectator players never burn; fire resistance still turns the fire's damage aside.
 */
public final class Tongs {
    /** Ticks between looks at a player's hands. */
    static final int POLL = 10;
    /** How long a bare-handed grip on hot metal burns. */
    static final float BURN_SECONDS = 2.0F;

    private Tongs() {
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % POLL == 0
                && !player.isCreative() && !player.isSpectator()) {
            long now = player.level().getGameTime();
            if (burns(player.getMainHandItem(), player.getOffhandItem(), now)
                    || burns(player.getOffhandItem(), player.getMainHandItem(), now)) {
                player.igniteForSeconds(BURN_SECONDS);
                Cue.want(player, Cue.hands(player), new ItemStack(Forge.TONGS.get()));
            }
        }
    }

    /** True when {@code held} is glowing hot and {@code other} is not a pair of tongs. */
    public static boolean burns(ItemStack held, ItemStack other, long now) {
        return !held.isEmpty() && held.has(Forge.HEAT.get()) && Heat.of(held, now) >= WorkpieceBlock.GLOW_AT
                && !holds(other);
    }

    /** True when the stack is a pair of tongs. */
    public static boolean holds(ItemStack stack) {
        return stack.is(Forge.TONGS_TAG);
    }

    /** Only the tool opposite the working stack participates, including a left-handed load. */
    static boolean opposite(ServerPlayer player, InteractionHand hand) {
        return holds(hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem());
    }

    /** True when the player has tongs in either hand. */
    public static boolean inHand(ServerPlayer player) {
        return holds(player.getItemInHand(InteractionHand.MAIN_HAND)) || holds(player.getItemInHand(InteractionHand.OFF_HAND));
    }
}
