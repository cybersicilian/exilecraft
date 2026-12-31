package com.cybersicilian.exile_core.house;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Unread notices belong to a particular claim. No need to load the sleeping character or keep its chunk awake. */
public final class HomeWatch {
    private static final int MAX = 16;
    private final ArrayDeque<String> notices = new ArrayDeque<>();
    private boolean enabled;
    private int earlier;

    public boolean enabled() { return enabled; }

    public boolean listen(boolean on) {
        if (enabled == on) return false;
        enabled = on;
        if (!on) drain();
        return true;
    }

    public void queue(String message) {
        if (!enabled || message.isBlank()) return;
        if (notices.size() == MAX) {
            notices.removeFirst();
            if (earlier < Integer.MAX_VALUE) earlier++;
        }
        notices.addLast(message.substring(0, Math.min(message.length(), 512)));
    }

    public List<String> drain() {
        if (notices.isEmpty()) return List.of();
        if (earlier > 0) notices.addFirst(earlier + " earlier visits.");
        var result = List.copyOf(notices);
        notices.clear();
        earlier = 0;
        return result;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putBoolean("listen", enabled);
        tag.putInt("earlier", earlier);
        var lines = new ListTag();
        for (var line : notices) lines.add(StringTag.valueOf(line));
        tag.put("notes", lines);
        return tag;
    }

    void load(CompoundTag tag) {
        enabled = tag.getBoolean("listen");
        notices.clear();
        earlier = Math.max(0, tag.getInt("earlier"));
        for (var line : tag.getList("notes", Tag.TAG_STRING)) queue(line.getAsString());
    }
}
