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
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** What keeps mobs from choosing you: a truce won by a perk, until it runs out or you strike, and the standing ones. */
final class Truce {
    static final int TICKS = 100;
    static final double OUT_OF_SIGHT = 16, ABSORBED = 4;

    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private record Rout(long until, java.util.Set<UUID> witnesses) {}
    private static final Map<UUID, Rout> ROUTED = new HashMap<>();

    // Only hostiles present at the kill lose the player. A later arrival never joined this rout.
    static void rout(ServerPlayer p,double radius) {
        long now=p.level().getGameTime();
        var witnesses=new java.util.HashSet<UUID>();
        for(var mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(radius),
                m->m.isAlive() && m.distanceToSqr(p)<=radius*radius
                        && (m instanceof net.minecraft.world.entity.monster.Enemy || m.getTarget()==p))){
            witnesses.add(mob.getUUID());
            if(mob.getTarget()==p || mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                    && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)==p)forget(mob);
        }
        if(!witnesses.isEmpty())ROUTED.put(p.getUUID(),new Rout(now+TICKS,witnesses));
    }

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
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m)) return;
        var rout=ROUTED.get(p.getUUID());
        if(rout!=null) {
            if(p.level().getGameTime()>=rout.until())ROUTED.remove(p.getUUID());
            else if(rout.witnesses().contains(m.getUUID())){e.setCanceled(true);return;}
        }
        if (m.distanceToSqr(p) > ABSORBED * ABSORBED && atStation(p) && SuperPerks.has(p, "artisan.absorbed")) {
            e.setNewAboutToBeSetTarget(null);
            return;
        }
        if(m.getType().is(Tags.EntityTypes.BOSSES))return;
        boolean far = !m.closerThan(p, OUT_OF_SIGHT);
        if (holds(p) || far && WildPerks.travels(p)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPursuit(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob m && m.getTarget() instanceof ServerPlayer p
                && atStation(p) && m.distanceToSqr(p) > ABSORBED * ABSORBED
                && SuperPerks.has(p, "artisan.absorbed")) {
            m.setTarget(null);
            m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            m.getNavigation().stop();
        }
    }

    /** Working at a station: a menu open that is more than a container's. */
    private static boolean atStation(ServerPlayer p) {
        var menu = p.containerMenu;
        return menu != p.inventoryMenu && !(menu instanceof net.minecraft.world.inventory.MerchantMenu
                || menu instanceof net.minecraft.world.inventory.HorseInventoryMenu || menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu
                || menu instanceof HopperMenu || menu instanceof DispenserMenu);
    }

    /** Striking ends it. */
    @SubscribeEvent
    public void onStrike(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0) return;
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            UNTIL.remove(p.getUUID());
            ROUTED.remove(p.getUUID());
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { ROUTED.remove(e.getEntity().getUUID()); UNTIL.remove(e.getEntity().getUUID()); }
}
