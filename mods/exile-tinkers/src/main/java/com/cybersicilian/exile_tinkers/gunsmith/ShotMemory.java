package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * What a shooter has done lately, for the forms' conditions ({@link GunForm.When}): when they last fired, how many
 * shots in the last {@link GunForm#LATELY_TICKS} ticks, and when they last killed. Kept per side (the client predicts
 * its own shots), in memory only; a gun mod's adapter calls {@link #fired} when one of its guns fires and
 * {@link #shot} when it composes a shot. Kills are seen on the server only, so the client never predicts
 * {@link GunForm.When#BLOODED}.
 */
public final class ShotMemory {
    private static final Map<UUID, Memory> SERVER = new ConcurrentHashMap<>();
    private static final Map<UUID, Memory> CLIENT = new ConcurrentHashMap<>();

    private static final class Memory {
        long lastShot = Long.MIN_VALUE;
        long lastKill = Long.MIN_VALUE;
        final ArrayDeque<Long> recent = new ArrayDeque<>();
    }

    private ShotMemory() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            if (e.getSource().getEntity() instanceof LivingEntity killer && !killer.level().isClientSide()) {
                memory(killer).lastKill = killer.level().getGameTime();
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            SERVER.remove(e.getEntity().getUUID());
            CLIENT.remove(e.getEntity().getUUID());
        });
    }

    private static Memory memory(LivingEntity who) {
        return (who.level().isClientSide() ? CLIENT : SERVER).computeIfAbsent(who.getUUID(), u -> new Memory());
    }

    /** The shooter just fired. Non-players are not remembered (a mob's gun reads as idle but for health and pose). */
    public static void fired(LivingEntity shooter) {
        if (!(shooter instanceof Player)) {
            return;
        }
        Memory m = memory(shooter);
        long now = shooter.level().getGameTime();
        synchronized (m) {
            m.lastShot = now;
            m.recent.addLast(now);
            trim(m, now);
        }
    }

    /** The shooter's state for the shot being composed, with this many rounds left in the gun. */
    public static GunForm.Shot shot(LivingEntity shooter, int roundsLeft) {
        long now = shooter.level().getGameTime();
        int sinceShot = Integer.MAX_VALUE;
        int lately = 0;
        int sinceKill = Integer.MAX_VALUE;
        if (shooter instanceof Player) {
            Memory m = memory(shooter);
            synchronized (m) {
                trim(m, now);
                sinceShot = since(m.lastShot, now);
                lately = m.recent.size();
                sinceKill = since(m.lastKill, now);
            }
        }
        return new GunForm.Shot(shooter.isCrouching(), shooter.isSprinting(), !shooter.onGround(),
                shooter.getHealth() / Math.max(1F, shooter.getMaxHealth()), sinceShot, lately, sinceKill, roundsLeft);
    }

    /**
     * What this shot changes on {@code gun} beyond the always-on effects already baked in at build
     * ({@link GunForm#beyondIdle}); empty for a gun with no build. For gun mods that read their numbers at build time
     * and offer a per-shot hook for only some stats (NTGL, #727).
     */
    public static Map<GunForm.Stat, GunForm.Change> beyondBuild(LivingEntity shooter, ItemStack gun, int roundsLeft) {
        GunBuild build = gun.get(Gunsmith.GUN_BUILD.get());
        return build == null ? Map.of() : GunForm.beyondIdle(build.effects(), shot(shooter, roundsLeft));
    }

    private static void trim(Memory m, long now) {
        while (!m.recent.isEmpty() && now - m.recent.peekFirst() > GunForm.LATELY_TICKS) {
            m.recent.removeFirst();
        }
    }

    private static int since(long then, long now) {
        return then == Long.MIN_VALUE ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, now - then);
    }
}
