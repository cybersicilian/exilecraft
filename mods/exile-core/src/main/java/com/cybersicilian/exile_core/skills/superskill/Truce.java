package com.cybersicilian.exile_core.skills.superskill;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** What keeps mobs from choosing you: a truce won by a perk, until it runs out or you strike, and the standing ones. */
final class Truce {
    static final int TICKS = 100;
    static final double OUT_OF_SIGHT = 16, ABSORBED = 4;

    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    /** Every mob within {@code range} but a boss loses {@code p}, and none takes them up again for {@link #TICKS}. */
    static void call(ServerPlayer p, double range) {
        UNTIL.put(p.getUUID(), p.level().getGameTime() + TICKS);
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range), m -> m.getTarget() == p)) {
            if (!m.getType().is(Tags.EntityTypes.BOSSES)) forget(m);
        }
    }

    /** The mob drops whom it was after. */
    static void forget(Mob m) {
        m.setTarget(null);
        m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        m.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
    }

    static boolean holds(Player p) {
        Long until = UNTIL.get(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)
                || m.getType().is(Tags.EntityTypes.BOSSES)) return;
        boolean far = !m.closerThan(p, OUT_OF_SIGHT);
        if (holds(p) || far && WildPerks.travels(p) || !m.closerThan(p, ABSORBED) && atStation(p) && SuperPerks.has(p, "artisan.absorbed")) {
            e.setCanceled(true);
        }
    }

    /** Working at a station: a menu open that is more than a container's. */
    private static boolean atStation(ServerPlayer p) {
        var menu = p.containerMenu;
        return menu != p.inventoryMenu && !(menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu
                || menu instanceof HopperMenu || menu instanceof DispenserMenu);
    }

    /** Striking ends it. */
    @SubscribeEvent
    public void onStrike(LivingIncomingDamageEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) UNTIL.remove(p.getUUID());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { UNTIL.remove(e.getEntity().getUUID()); }
}
