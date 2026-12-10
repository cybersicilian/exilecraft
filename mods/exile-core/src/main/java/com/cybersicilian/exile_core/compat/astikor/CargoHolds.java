package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile_core.body.Needs;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.vehicle.HoldMenu;
import com.cybersicilian.exile_core.vehicle.Loads;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.jusipat.astikorcartsredux.entity.AbstractCargoCart;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The goods carts' holds (wheelbarrow, hand cart, supply cart), limited Eco's way by {@link VehicleKind}'s slots and
 * weight: the hold menu, what automation may put in, the synced load the renderer piles up, and the drag a load puts
 * on whoever draws it: slower, and for a person, calories for every block hauled (#912). Astikor's containers are bigger (27 and 54); slots past the kind's count stay shut, and what
 * an older cart still holds there is set down beside it when the hold is opened.
 */
public final class CargoHolds {
    private static final ResourceLocation DRAG = ResourceLocation.fromNamespaceAndPath("exile_core", "cart_load");
    /** Speed lost at a full load: a person with a barrow or hand cart, or any animal at its own cart. */
    private static final double DRAG_FITTED = 0.3;
    /** ...and a person between the shafts of a cart built for a draft animal. */
    private static final double DRAG_MISFIT = 0.6;
    /** Calories a person spends hauling a full hold one block with a barrow or hand cart; a part load costs its share. */
    private static final double HAUL_FITTED = 0.5;
    /** ...and between the shafts of a cart built for a draft animal. */
    private static final double HAUL_MISFIT = 1.0;

    private CargoHolds() {}

    /** The kind of a goods cart, if it is one. */
    public static Optional<VehicleKind> kind(Entity cart) {
        return VehicleKind.of(cart).filter(VehicleKind::carriesGoods);
    }

    /** Opens the cart's hold for the player. */
    public static void open(ServerPlayer player, AbstractCargoCart cart) {
        VehicleKind kind = kind(cart).orElse(null);
        if (kind == null) return;
        cart.unpackLootTable(player);
        for (int i = kind.slots; i < cart.getContainerSize(); i++) {
            ItemStack shut = cart.removeItemNoUpdate(i);
            if (!shut.isEmpty()) cart.spawnAtLocation(shut);
        }
        HoldMenu.open(player, cart, kind.slots, kind.capacity, cart.getDisplayName());
    }

    /** Automation's way in (hoppers, nearby storage): only the open slots, only while the weight allows. */
    public static boolean canPlace(AbstractCargoCart cart, int slot, ItemStack stack) {
        VehicleKind kind = kind(cart).orElse(null);
        if (kind == null) return true;
        return slot < kind.slots && Loads.room(cart, kind.slots, kind.capacity, stack) >= 1;
    }

    /** Weighs the hold after a change: the share for the renderer, and the drag on whoever draws it. Server side. */
    public static void weigh(AbstractCargoCart cart) {
        if (cart.level().isClientSide()) return;
        VehicleKind kind = kind(cart).orElse(null);
        if (kind == null) return;
        ((CartLoad) cart).exile$setLoad(Math.min(1.0F, Loads.of(cart, kind.slots) / kind.capacity));
        drag(cart);
    }

    /** Sets the drawer's speed for the load (Astikor's own pull modifiers stay as they are). */
    public static void drag(AbstractDrawnEntity cart) {
        if (cart.level().isClientSide() || !(cart.getPulling() instanceof LivingEntity drawer)) return;
        AttributeInstance speed = drawer.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(DRAG);
        VehicleKind kind = kind(cart).orElse(null);
        if (kind == null || !(cart instanceof CartLoad load) || load.exile$load() <= 0.0F) return;
        double per = drawer instanceof Player && !kind.byHand ? DRAG_MISFIT : DRAG_FITTED;
        speed.addTransientModifier(new AttributeModifier(DRAG, -per * load.exile$load(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** The calories {@code blocks} of hauling cost a person: by the share of the hold loaded, double in a draft cart's shafts. */
    public static double haulCost(VehicleKind kind, float load, double blocks) {
        return Math.max(0, blocks) * Math.max(0, load) * (kind.byHand ? HAUL_FITTED : HAUL_MISFIT);
    }

    /**
     * Charges {@code player}, drawing {@code cart}, for {@code blocks} hauled (the cart's own tick sums the ground it
     * covers, mixin/compat/astikor/DrawnPullMixin). An empty hold costs nothing past walking. Returns what was spent.
     */
    public static double haul(ServerPlayer player, AbstractDrawnEntity cart, double blocks) {
        if (blocks <= 0 || player.isCreative() || player.isSpectator() || Needs.off(player)) return 0;
        VehicleKind kind = kind(cart).orElse(null);
        if (kind == null || !(cart instanceof CartLoad load)) return 0;
        double cost = haulCost(kind, load.exile$load(), blocks);
        return cost <= 0 ? 0 : ExileXp.of(player).calories().drain(cost);
    }

    /** Takes the drag off a drawer that let go. */
    public static void release(Entity drawer) {
        if (drawer instanceof LivingEntity living && !living.level().isClientSide()) {
            AttributeInstance speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(DRAG);
        }
    }
}
