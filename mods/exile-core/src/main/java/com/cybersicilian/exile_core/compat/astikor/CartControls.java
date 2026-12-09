package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile_core.anim.Moves;
import com.cybersicilian.exile_core.mixin.compat.astikor.DrawnInventoryAccess;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import com.jusipat.astikorcartsredux.entity.AnimalCartEntity;
import com.jusipat.astikorcartsredux.entity.PlowEntity;
import com.jusipat.astikorcartsredux.entity.SupplyCartEntity;
import com.jusipat.astikorcartsredux.util.NiftyWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Drawn vehicles work like Eco's (Ian, 2026-12-04): you use the thing itself, no hidden key.
 * <ul>
 *   <li>Use a parked vehicle to take hold of it; riding a horse, use it to hitch the horse.</li>
 *   <li>Use the vehicle you (or your horse) draw to let go; it stays where it stands.</li>
 *   <li>Use a cart something else draws to take its seat, when it has one.</li>
 *   <li>Sneak-use a goods cart to open its hold ({@link CargoHolds}); a wheelbarrow you push with its nose at a
 *       stockpile or container tips its load instead. Sneak-use the plow you draw to raise or lower its share.</li>
 * </ul>
 * Astikor's cart key still works. Other sneak-uses stay Astikor's (the seed drill's and plow's trays, unloading the
 * animal cart), and so does a banner on a supply cart. Both sides run this; the client only predicts the swing.
 */
public final class CartControls {
    private CartControls() {}

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractDrawnEntity vehicle)) return;
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            // The main hand decided; never let the off hand reach Astikor's own, unweighed chest menu.
            if (CargoHolds.kind(vehicle).isPresent()) cancel(event, InteractionResult.PASS);
            return;
        }
        InteractionResult result = use(vehicle, player);
        if (result != null) cancel(event, result);
    }

    /** What using the vehicle does; null leaves it to Astikor. */
    @Nullable
    private static InteractionResult use(AbstractDrawnEntity vehicle, Player player) {
        boolean client = player.level().isClientSide();
        if (player.getVehicle() == vehicle) return null;
        boolean sneak = player.isSecondaryUseActive();
        if (!sneak && vehicle instanceof SupplyCartEntity && player.getMainHandItem().getItem() instanceof BannerItem) return null;
        Entity drawer = player.getVehicle() != null ? player.getVehicle() : player;
        if (sneak) return sneakUse(vehicle, player, drawer, client);
        if (client) {
            Moves.moment("living/take_hold");   // grip the handles or let go (#2886)
            Moves.play("living/take_hold");
            return InteractionResult.SUCCESS;
        }
        Entity drawing = vehicle.getPulling();
        if (drawing == drawer) {
            vehicle.setPulling(null);
        } else if (drawing == null && !NiftyWorld.get(vehicle.level()).isPulling(drawer)) {
            vehicle.setPulling(drawer);
            if (vehicle.getPulling() != drawer) sit(vehicle, player);
        } else {
            sit(vehicle, player);
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    private static InteractionResult sneakUse(AbstractDrawnEntity vehicle, Player player, Entity drawer, boolean client) {
        if (vehicle instanceof AbstractCargoCart cart && CargoHolds.kind(cart).isPresent()) {
            if (client) {
                if (cart instanceof WheelbarrowEntity barrow && barrow.getPulling() == player) {   // #2886
                    Moves.moment("living/tip_barrow");
                    Moves.play("living/tip_barrow");
                }
                return InteractionResult.SUCCESS;
            }
            boolean tipped = cart instanceof WheelbarrowEntity barrow && barrow.getPulling() == player && barrow.tip();
            if (!tipped && player instanceof ServerPlayer server) CargoHolds.open(server, cart);
            return InteractionResult.CONSUME;
        }
        if (vehicle instanceof PlowEntity plow && plow.getPulling() == drawer) {
            if (!client) ((DrawnInventoryAccess) (Object) plow).exile$interactNotOpen(player, InteractionHand.MAIN_HAND);
            return InteractionResult.sidedSuccess(client);
        }
        return null;
    }

    /** Takes the seat of a cart that has one: the supply cart's bench, the animal cart's. */
    private static void sit(AbstractDrawnEntity vehicle, Player player) {
        if (vehicle instanceof SupplyCartEntity || vehicle instanceof AnimalCartEntity) player.startRiding(vehicle);
    }

    private static void cancel(PlayerInteractEvent.EntityInteract event, InteractionResult result) {
        event.setCanceled(true);
        event.setCancellationResult(result);
    }
}
