package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The Ledger's last page (Act 11 ending, #3417; {@code docs/bosses/20-hollow-star.md}): inscribed once on the overworld
 * when the Hollow Star first falls, recording the Reckoning day, the bosses felled along the way, and the names of the
 * party who carried the Last Star home. Repeat kills never overwrite the original inscription.
 */
public final class LastPage extends SavedData {
    public static final String KEY = "last_page";
    private static final String NAME = "exile_core_last_page";

    /** Immutable snapshot sent to the client inside {@link LedgerView}. */
    public record Snapshot(boolean written, long day, String epigraph, List<String> party, int bossesFelled) {
        public static final Snapshot EMPTY = new Snapshot(false, LedgerNotes.UNDATED, "", List.of(), 0);

        public Snapshot {
            party = List.copyOf(party);
        }
    }

    /** Client: the Last Page from the latest Ledger packet sent by the server. */
    public static Snapshot latest = Snapshot.EMPTY;

    private static final String EPIGRAPH = "exile_core.ledger.last_page.epigraph";
    private boolean written;
    private String epigraph = EPIGRAPH;
    private long day = LedgerNotes.UNDATED;
    private final List<String> party = new ArrayList<>();
    private int bossesFelled;

    public static LastPage get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LastPage::new, LastPage::load, null), NAME);
    }

    /**
     * Inscribes the Ledger's last page for the world on the first fall of the Hollow Star. Returns {@code true} when
     * newly inscribed, or {@code false} when already written (repeat kills leave the first inscription intact).
     */
    public static boolean inscribe(MinecraftServer server, Collection<ServerPlayer> group) {
        LastPage page = get(server);
        if (page.written) return false;
        Set<String> names = new LinkedHashSet<>();
        for (ServerPlayer p : group) {
            String name = p.getDisplayName().getString().trim();
            if (!name.isEmpty()) names.add(name);
        }
        if (names.isEmpty()) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                String name = p.getDisplayName().getString().trim();
                if (!name.isEmpty()) names.add(name);
            }
        }
        int bosses = 0;
        for (Event e : ExileServices.chronicle().events(server)) {
            if ("boss_slain".equals(e.kind())) bosses++;
        }
        page.written = true;
        page.day = WorldCalendar.today(server);
        page.party.clear();
        page.party.addAll(names);
        page.bossesFelled = bosses;
        page.setDirty();
        for (ServerPlayer p : new LinkedHashSet<>(group)) {
            LedgerNotes.add(server, Characters.id(p), "exile_core.ledger.last_page.note");
            Ledger.noted(p);
        }
        return true;
    }

    /**
     * Tests only: a blank page again. The page is the world's, saved with it, so a GameTest world that has run before
     * (or one where a Hollow Star already fell) starts with it written.
     */
    static void blank(MinecraftServer server) {
        LastPage page = get(server);
        page.written = false;
        page.day = LedgerNotes.UNDATED;
        page.party.clear();
        page.bossesFelled = 0;
        page.setDirty();
    }

    public Snapshot snapshot() {
        return written ? new Snapshot(true, day, epigraph, party, bossesFelled) : Snapshot.EMPTY;
    }

    public static CompoundTag write(ServerPlayer player) {
        return get(player.server).toTag();
    }

    public static Snapshot read(CompoundTag tag) {
        if (tag == null || !tag.getBoolean("written")) return Snapshot.EMPTY;
        long d = tag.contains("day") ? tag.getLong("day") : LedgerNotes.UNDATED;
        List<String> names = new ArrayList<>();
        ListTag list = tag.getList("party", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String s = list.getString(i);
            if (!s.isEmpty()) names.add(s);
        }
        return new Snapshot(true, d, tag.contains("epigraph") ? tag.getString("epigraph") : EPIGRAPH, names, tag.getInt("bosses"));
    }

    private CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("written", written);
        if (!written) return t;
        if (day != LedgerNotes.UNDATED) t.putLong("day", day);
        t.putString("epigraph", epigraph);
        t.putInt("bosses", bossesFelled);
        ListTag list = new ListTag();
        for (String name : party) list.add(StringTag.valueOf(name));
        t.put("party", list);
        return t;
    }

    static LastPage load(CompoundTag tag, HolderLookup.Provider registries) {
        LastPage page = new LastPage();
        Snapshot s = read(tag);
        page.written = s.written();
        page.day = s.day();
        page.epigraph = s.epigraph();
        page.party.addAll(s.party());
        page.bossesFelled = s.bossesFelled();
        return page;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.merge(toTag());
        return tag;
    }
}
