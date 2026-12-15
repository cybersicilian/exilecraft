package com.cybersicilian.exile_frontier.wardens;

import com.cybersicilian.exile_core.automata.Automata;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What wakes the Artificers' wardens, and what turns one cold again (#3486; docs/inspiration/2026-12-06-mobs-for-scaling.md
 * P5, dormant clusters: a visible threat that sleeps until you touch it, so the player picks the time).
 *
 * <p>A cluster is every sleeping warden within {@link #CLUSTER} blocks of where the waking began. Four things wake:
 * <ul>
 *   <li><b>A charged cell taken.</b> A player who lifts a charged Resonance cell off the floor, or closes a chest
 *   holding more charged cells than when it was opened, wakes the whole cluster round them ({@link #taken}).</li>
 *   <li><b>Power.</b> Redstone power reaching the block a warden stands in, or the floor under it, wakes its whole
 *   cluster ({@link WardenEntity#powered}).</li>
 *   <li><b>A blow.</b> A warden struck by something living wakes, alone, and so do the Winders of its cluster, which
 *   then run to wind the rest ({@link WardenEntity#hurt}): stop the Winders and the hall is taken one at a time.</li>
 *   <li><b>A Winder's key</b> ({@link WinderWind}).</li>
 * </ul>
 * Every waking takes {@link WardenEntity#WAKE_TICKS} ticks of ticking first.
 *
 * <p><b>The Doorward's cell.</b> Sneak-use an empty hand on a Doorward from behind and its cell comes out into the
 * hand ({@link #pull}): the Doorward is cold for good, and the cell is a flat Resonance cell to wind and use.
 *
 * <p>Only the cell counts while a chest is open are kept here, and they are forgotten when it closes.
 */
public final class WardenWakes {
    /** How far a waking spreads from where it began. */
    public static final double CLUSTER = 12.0;

    /** Charged cells each player carried when they opened the container they have open. */
    private static final Map<UUID, Integer> OPENED = new HashMap<>();

    private WardenWakes() {}

    public static void listen() {
        NeoForge.EVENT_BUS.addListener(WardenWakes::onPickup);
        NeoForge.EVENT_BUS.addListener(WardenWakes::onOpen);
        NeoForge.EVENT_BUS.addListener(WardenWakes::onClose);
        NeoForge.EVENT_BUS.addListener(WardenWakes::onUse);
    }

    /**
     * Wakes every sleeping warden within {@code range} of {@code at}, or with {@code windersOnly} only the Winders.
     * How many began to wake.
     */
    public static int rouse(ServerLevel level, Vec3 at, double range, boolean windersOnly) {
        int woken = 0;
        for (WardenEntity warden : level.getEntitiesOfClass(WardenEntity.class, new AABB(at, at).inflate(range),
                w -> w.sleeping() && (!windersOnly || w.winder()))) {
            warden.wake();
            woken++;
        }
        return woken;
    }

    /** {@code player} has taken a charged cell: the cluster round them wakes. How many began to wake. */
    public static int taken(ServerPlayer player) {
        return rouse(player.serverLevel(), player.position(), CLUSTER, false);
    }

    /** The charged Resonance cells {@code player} carries. */
    public static int charged(Player player) {
        Inventory inventory = player.getInventory();
        int cells = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (Automata.charge(stack) > 0) cells += stack.getCount();
        }
        return cells;
    }

    private static void onPickup(ItemEntityPickupEvent.Post e) {
        if (e.getPlayer() instanceof ServerPlayer player && Automata.charge(e.getOriginalStack()) > 0) taken(player);
    }

    private static void onOpen(PlayerContainerEvent.Open e) {
        if (e.getEntity() instanceof ServerPlayer player) opened(player);
    }

    private static void onClose(PlayerContainerEvent.Close e) {
        if (e.getEntity() instanceof ServerPlayer player) closed(player);
    }

    /** {@code player} opened a container: their charged cells are counted. Public for the GameTests. */
    public static void opened(ServerPlayer player) {
        OPENED.put(player.getUUID(), charged(player));
    }

    /**
     * {@code player} closed it: carrying more charged cells than at the opening, they took one, and the cluster round
     * them wakes. How many began to wake. Public for the GameTests.
     */
    public static int closed(ServerPlayer player) {
        Integer before = OPENED.remove(player.getUUID());
        return before != null && charged(player) > before ? taken(player) : 0;
    }

    private static void onUse(PlayerInteractEvent.EntityInteract e) {
        WardenEntity warden = wardenOf(e.getTarget());
        Player player = e.getEntity();
        if (warden == null || e.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !e.getItemStack().isEmpty() || !pullable(warden, player)) {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        if (player instanceof ServerPlayer server) pull(warden, server);
    }

    /** The warden {@code target} is, or is a hitbox of. */
    private static @Nullable WardenEntity wardenOf(Entity target) {
        if (target instanceof WardenEntity warden) return warden;
        return target instanceof MonsterPartEntity<?> part && part.parent instanceof WardenEntity warden ? warden : null;
    }

    /** A Doorward with its cell still in, and {@code player} behind it (outside the arc its plates cover). */
    static boolean pullable(WardenEntity warden, Player player) {
        return warden.doorward() && warden.isAlive() && !warden.broken(WardenParts.CELL)
                && !warden.inFront(player.position(), WardenEntity.PLATE_ARC);
    }

    /**
     * Pulls the Doorward's cell into {@code player}'s hands from behind: it runs down for good, and the player has a
     * flat Resonance cell. False (and nothing done) from the front, or when the cell is already gone.
     */
    public static boolean pull(WardenEntity warden, ServerPlayer player) {
        if (!pullable(warden, player)) return false;
        warden.runDown();
        warden.parts().shatter(WardenParts.CELL, true); // the bone hides; no second run-down
        ItemStack cell = new ItemStack(Automata.RESONANCE_CELL.get());
        if (!player.addItem(cell)) player.drop(cell, false);
        warden.level().playSound(null, warden.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.0F, 0.8F);
        return true;
    }
}
