package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.CompanyConfig;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Slowly exchanges actual discoveries between nearby party members, never atlas pins or personal rewards. */
public final class PartyDiscoveries {
    private static final int BUDGET = 8; // per record and player per second, independent of discovery history size
    private static final Map<ServerPlayer, Cursor> CURSORS = new WeakHashMap<>();
    private PartyDiscoveries() {}
    private static final class Cursor {
        final UUID character;
        final Scan landmarks = new Scan(), places = new Scan();
        Cursor(UUID character) { this.character = character; }
    }
    private static final class Scan {
        CompoundTag source;
        Iterator<String> keys;
        void reset() { source = null; keys = null; }
    }
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) CURSORS.remove(p);
    }
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || p.isSpectator()
                || p instanceof FakePlayer || !Characters.created(p)) return;
        List<ServerPlayer> near = Fellows.partyNear(p, p.position(), CompanyConfig.shareRange());
        if (near.size() < 2) { CURSORS.remove(p); return; }
        UUID character = Characters.id(p);
        Cursor cursor = CURSORS.get(p);
        if (cursor == null || !character.equals(cursor.character)) {
            cursor = new Cursor(character); CURSORS.put(p, cursor);
        }
        scan(p, near, LandmarkDiscovery.KEY, cursor.landmarks);
        scan(p, near, PlaceDiscovery.KEY, cursor.places);
    }
    private static void scan(ServerPlayer from, List<ServerPlayer> near, String record, Scan scan) {
        CompoundTag source = from.getPersistentData().getCompound(record);
        if (scan.source != source || scan.keys == null) {
            scan.source = source;
            scan.keys = source.getAllKeys().iterator();
        }
        try {
            for (int n = 0; n < BUDGET; n++) {
                if (!scan.keys.hasNext()) { scan.reset(); break; }
                String key = scan.keys.next();
                CompoundTag entry = source.getCompound(key);
                // The firsts register admits only actual discoveries, not books, homes or private user marks.
                if (!eligible(key, entry, Discoveries.firstBy(from.server, key) != null)) continue;
                for (ServerPlayer to : near) {
                    if (to == from || to instanceof FakePlayer || !Characters.created(to)) continue;
                    CompoundTag target = to.getPersistentData().getCompound(record);
                    if (share(target, key, entry)) to.getPersistentData().put(record, target);
                }
            }
        } catch (ConcurrentModificationException changed) {
            // Another discovery arrived while this cursor was walking the tag; resume from the beginning next pass.
            scan.reset();
        }
    }
    static boolean eligible(String key, CompoundTag entry, boolean foundOnServer) {
        return foundOnServer && !entry.getBoolean("charted") && !entry.getBoolean("home") && !key.equals("exile_core:home");
    }
    static boolean share(CompoundTag target, String key, CompoundTag entry) {
        if (target.contains(key)) return false;
        CompoundTag copy = entry.copy();
        copy.putBoolean("charted", true);
        target.put(key, copy);
        return true;
    }
}
