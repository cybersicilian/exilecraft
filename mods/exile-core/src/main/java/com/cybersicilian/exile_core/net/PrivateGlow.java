package com.cybersicilian.exile_core.net;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * A glowing outline only one player sees (#972: Soulsight lights hostiles for its drinker alone). Vanilla's Glowing
 * effect sets a shared entity flag every watcher reads; this sends the drinker alone a copy of the entity's flags with
 * the glowing bit set, so no client-side code is needed. The bit holds until the entity's flags next change on the
 * server (it catches fire, crouches), so a caller re-sends it about once a second while the sight lasts, and
 * {@link #show} gives each entity that drops out of the set its true flags back.
 */
public final class PrivateGlow {
    /** Entity's shared flags: data id 0, a byte; bit 6 is the glowing outline. */
    private static final int FLAGS_ID = 0;
    private static final byte GLOWING = 1 << 6;
    private static final Map<UUID, Set<Integer>> LIT = new HashMap<>();

    private record Flash(UUID viewer,UUID entity,int id,long until) {}
    private static final Map<ServerPlayer,Map<UUID,Flash>> FLASHES = new java.util.WeakHashMap<>();
    private PrivateGlow() {}

    /** Temporary highlights can overlap Soulsight and scent without changing shared effect flags. */
    public static synchronized void flash(ServerPlayer viewer,Entity subject,int ticks) {
        if (subject.level()!=viewer.level() || !subject.isAlive()) return;
        var owner=com.cybersicilian.exile_core.character.Characters.id(viewer);
        var notices = FLASHES.computeIfAbsent(viewer,k->new HashMap<>());
        var old = notices.get(subject.getUUID());
        long until = viewer.level().getGameTime() + ticks;
        if (old != null && old.viewer().equals(owner) && old.id() == subject.getId()) until = Math.max(until,old.until());
        notices.put(subject.getUUID(),new Flash(owner,subject.getUUID(),subject.getId(),until));
        send(viewer,subject,(byte)(flags(subject)|GLOWING));
    }

    public static synchronized void tick(ServerPlayer viewer) {
        if (FLASHES.isEmpty()) return;
        var current=FLASHES.get(viewer);
        if (current==null) return;
        current.values().removeIf(f -> {
            var e=viewer.serverLevel().getEntity(f.id());
            if (e==null || !e.getUUID().equals(f.entity())) return true;
            if (!e.isAlive() || viewer.level().getGameTime()>=f.until()
                    || !com.cybersicilian.exile_core.character.Characters.is(viewer,f.viewer())) {
                if (!LIT.getOrDefault(viewer.getUUID(),Set.of()).contains(f.id())) send(viewer,e,flags(e));
                return true;
            }
            if (viewer.tickCount%10==0) send(viewer,e,(byte)(flags(e)|GLOWING));
            return false;
        });
        if (current.isEmpty()) FLASHES.remove(viewer);
    }

    /** Outlines {@code lit} for {@code viewer} alone, and un-outlines what it lit last time and isn't in {@code lit}. */
    public static synchronized void show(ServerPlayer viewer, Collection<? extends Entity> lit) {
        Set<Integer> now = new HashSet<>();
        for (Entity e : lit) {
            now.add(e.getId());
            send(viewer, e, (byte) (flags(e) | GLOWING));
        }
        Set<Integer> before = LIT.put(viewer.getUUID(), now);
        if (before != null) restore(viewer, before, now);
    }

    /** Releases continuous outlines. Timed disclosures may still be active. */
    public static synchronized void clear(ServerPlayer viewer) {
        Set<Integer> before = LIT.remove(viewer.getUUID());
        if (before != null) restore(viewer, before, Set.of());
    }

    /** Retire both continuous and timed outlines while the old player and tracked entities still exist. */
    public static synchronized void leaveBody(ServerPlayer viewer) {
        var notices = FLASHES.remove(viewer);
        clear(viewer);
        if (notices == null) return;
        for (var f : notices.values()) {
            var e = viewer.serverLevel().getEntity(f.id());
            if (e != null && e.getUUID().equals(f.entity())) send(viewer,e,flags(e));
        }
    }

    /** The ids of what {@code viewer} sees outlined through this now (empty when nothing). */
    public static synchronized Set<Integer> lit(ServerPlayer viewer) {
        Set<Integer> visible = new HashSet<>(LIT.getOrDefault(viewer.getUUID(), Set.of()));
        var notices = FLASHES.get(viewer);
        if (notices != null) {
            for (var f : notices.values()) if (viewer.level().getGameTime() < f.until()
                    && com.cybersicilian.exile_core.character.Characters.is(viewer,f.viewer())) visible.add(f.id());
        }
        return Set.copyOf(visible);
    }

    /** Forgets a player who left (their client is gone, so there is nothing to give back). */
    public static synchronized void forget(UUID player) {
        LIT.remove(player);
        FLASHES.keySet().removeIf(p -> p.getUUID().equals(player));
    }

    private static void restore(ServerPlayer viewer, Set<Integer> before, Set<Integer> keep) {
        for (int id : before) {
            if (keep.contains(id)) continue;
            Entity e = viewer.serverLevel().getEntity(id);
            if (e != null && !FLASHES.getOrDefault(viewer,Map.of()).containsKey(e.getUUID())) send(viewer, e, flags(e));
        }
    }

    /** The entity's shared flags as the server holds them (an absent value is the default, 0). */
    static byte flags(Entity e) {
        List<SynchedEntityData.DataValue<?>> set = e.getEntityData().getNonDefaultValues();
        if (set == null) return 0;
        for (SynchedEntityData.DataValue<?> v : set) {
            if (v.id() == FLAGS_ID && v.value() instanceof Byte b) return b;
        }
        return 0;
    }

    private static void send(ServerPlayer viewer, Entity e, byte flags) {
        if (viewer.connection == null) return;  // a test's fake player before it has a connection
        viewer.connection.send(new ClientboundSetEntityDataPacket(e.getId(),
                List.of(new SynchedEntityData.DataValue<>(FLAGS_ID, EntityDataSerializers.BYTE, flags))));
    }
}
