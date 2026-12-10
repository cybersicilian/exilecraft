package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Arrow-catching, the Wooden prefab's born trait (Immersive Armors' wooden set, the Act 0 armour; DESIGN-CALLS gear
 * call 10, #3018): an arrow that hits the wearer can lodge in the boards and do no harm. Each wooden piece gives a
 * fifth of a chance, so a full set catches four arrows in five. A caught arrow that could be picked up goes to the
 * wearer (a player's inventory, else dropped at their feet). Tridents are not arrows. The trait itself is data
 * ({@code tinkering/modifiers/arrow_catching.json}, no modules).
 */
public final class ArrowCatching {
    public static final ModifierId ARROW_CATCHING = new ModifierId(ExileTinkers.id("arrow_catching"));
    /** Chance per worn piece that an arrow lodges. */
    static final float PER_PIECE = 0.2F;

    private ArrowCatching() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ArrowCatching::onImpact);
    }

    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity wearer) || wearer.level().isClientSide()) return;
        if (!catches(Worn.pieces(wearer, ARROW_CATCHING), wearer.getRandom())) return;
        event.setCanceled(true);
        if (arrow.pickup == AbstractArrow.Pickup.ALLOWED) {
            ItemStack caught = arrow.getPickupItemStackOrigin().copy();
            if (wearer instanceof Player player) {
                player.getInventory().placeItemBackInInventory(caught);
            } else if (!caught.isEmpty()) {
                wearer.spawnAtLocation(caught);
            }
        }
        arrow.discard();
        wearer.level().playSound(null, wearer.blockPosition(), SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** Whether an arrow lodges in {@code pieces} wooden pieces. */
    static boolean catches(int pieces, RandomSource random) {
        return pieces > 0 && random.nextFloat() < chance(pieces);
    }

    static float chance(int pieces) {
        return Math.min(1.0F, PER_PIECE * pieces);
    }
}
