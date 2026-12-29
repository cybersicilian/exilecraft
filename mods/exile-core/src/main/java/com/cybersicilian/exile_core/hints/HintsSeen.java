package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.hints.RecentHints;
import com.cybersicilian.exile_core.data.IdSet;
import java.util.List;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * The first-steps hints a player has already been shown, and the calendar day each was written in the Ledger's Diary.
 * Kept through death, so a hint never repeats. Also the lines the player cleared from the hint journal
 * ({@link HintClear}), by text key.
 */
public final class HintsSeen extends IdSet {
    private final Map<String, Long> days = new HashMap<>();
    private final Set<String> cleared = new LinkedHashSet<>();

    private HintBook recentBook;
    private List<String> visible = List.of();

    /** Each reload installs a fresh book. The history itself belongs to this attachment. */
    List<String> visible(HintBook book) {
        if (recentBook != book) {
            visible = RecentHints.of(ids(), book).stream().filter(text -> !cleared.contains(text)).toList();
            recentBook = book;
        }
        return visible;
    }

    @Override
    public void add(String id) {
        if (!has(id)) recentBook = null;
        super.add(id);
    }

    /** Written on calendar day {@code day}. */
    public void add(String id, long day) {
        add(id);
        days.put(id, day);
    }

    /** The calendar day a hint was written; empty for one met before days were kept. */
    public OptionalLong day(String id) {
        Long d = days.get(id);
        return d == null ? OptionalLong.empty() : OptionalLong.of(d);
    }

    /** The lines cleared from the journal. */
    public Set<String> cleared() { return Collections.unmodifiableSet(cleared); }

    /** Clears {@code lines} from the journal; only those among its {@code recent} ones are kept, as no other can show. */
    void clearLines(Collection<String> lines, Collection<String> recent) {
        recentBook = null;
        cleared.addAll(lines);
        cleared.retainAll(recent);
    }

    /** A line met anew shows again. */
    void showLine(String text) { if (cleared.remove(text)) recentBook = null; }

    @Override
    public void clear() {
        super.clear();
        recentBook = null;
        days.clear();
        cleared.clear();
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = super.serializeNBT(provider), at = new CompoundTag();
        days.forEach(at::putLong);
        tag.put("days", at);
        ListTag gone = new ListTag();
        for (String text : cleared) gone.add(StringTag.valueOf(text));
        tag.put("cleared", gone);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        super.deserializeNBT(provider, tag);
        recentBook = null;
        days.clear();
        CompoundTag at = tag.getCompound("days");
        for (String id : at.getAllKeys()) days.put(id, at.getLong(id));
        cleared.clear();
        for (Tag t : tag.getList("cleared", Tag.TAG_STRING)) cleared.add(t.getAsString());
    }
}
