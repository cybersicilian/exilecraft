package com.cybersicilian.exile_tinkers.act0.knapping;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Hammerstones wear out (Ian, 2026-11-29: "loose stones and bow drills etc. should have durability"). Each strike
 * that takes a chip off uses one; at the end the stone shatters with a sound.
 *
 * <p>How, without making stones unstackable: hammerstones are stackable items (our loose rocks, vanilla flint,
 * cobblestone), so fresh stones carry no wear and stack as before. The first strike splits one stone off the stack
 * in hand and gives that one stone vanilla's own durability components ({@code max_stack_size} 1, {@code max_damage}
 * from its knapping stone row's {@code hammer_uses}, {@code damage} 0): it is now a worn hammerstone with a real
 * durability bar, and the rest of the stack moves to another slot (or drops when the inventory is full). Wear is
 * counted here, not through {@code hurtAndBreak}, so Core's broken-gear rule (which keeps broken tools instead of
 * destroying them) doesn't keep a broken pebble.
 *
 * <p>A worn hammerstone no longer places as a block (Exile Core's {@code WornPlacement}), so setting it down and
 * mining it back can't reset its wear.
 *
 * <p>TODO(animation agent): a strike swing for the hammerstone hand would hook in at {@link #strike}.
 */
public final class HammerWear {
    private HammerWear() {
    }

    /** Cuts a bare knapped blade ({@code #exile_tinkers:bare_blades}) lasts as a knife before it snaps. */
    public static final int BLADE_USES = 96;

    /** One strike with the stone in {@code hand}. */
    public static void strike(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            wear(player, hand, KnapTable.hammerUses(held));
        }
    }

    /**
     * One use of the stackable item in {@code hand}, which lasts {@code uses} uses: a hammerstone's strike, a bare blade's
     * cut. The first use splits one off the stack and gives it durability, as above.
     */
    public static void wear(ServerPlayer player, InteractionHand hand, int uses) {
        if (player.getAbilities().instabuild) {
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            return;
        }
        ItemStack worn = held;
        if (!held.has(DataComponents.MAX_DAMAGE)) {
            worn = held.split(1);
            worn.set(DataComponents.MAX_STACK_SIZE, 1);
            worn.set(DataComponents.MAX_DAMAGE, uses);
            worn.set(DataComponents.DAMAGE, 0);
            ItemStack rest = held;
            player.setItemInHand(hand, worn);
            if (!rest.isEmpty() && !player.getInventory().add(rest)) {
                player.drop(rest, false);
            }
        }
        int damage = worn.getDamageValue() + 1;
        if (damage < worn.getMaxDamage()) {
            worn.setDamageValue(damage);
            return;
        }
        ServerLevel level = player.serverLevel();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, worn.copyWithCount(1)),
                player.getX(), player.getEyeY() - 0.4, player.getZ(), 10, 0.15, 0.1, 0.15, 0.06);
        level.playSound(null, player.blockPosition(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.9F, 1.3F);
        worn.shrink(1);
    }
}
