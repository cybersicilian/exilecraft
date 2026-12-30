package com.cybersicilian.exile_core.compat.computercraft;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.nbt.CompoundTag;

/** Notes belong to a single authored file. No edit of the user's Lua source is necessary. */
final class LineNotes {
    private final Map<Integer, String> lines = new TreeMap<>();
    private long opened;

    void seen() { opened++; }
    long opened() { return opened; }

    boolean annotate(int line, String words) {
        String text = words.strip();
        if (line < 1 || line > 65535 || text.isEmpty() || text.length() > 120
                || text.chars().anyMatch(Character::isISOControl)) return false;
        if (text.equals("-")) return lines.remove(line) != null;
        if (lines.size() >= 16 && !lines.containsKey(line)) return false;
        lines.put(line, text);
        return true;
    }

    String read() {
        return lines.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining("\n"));
    }

    LineNotes copy() {
        var copy = new LineNotes();
        copy.lines.putAll(lines);
        return copy;
    }

    void save(CompoundTag file) {
        if (lines.isEmpty()) return;
        var data = new CompoundTag();
        lines.forEach((n, words) -> data.putString(n.toString(), words));
        file.put("notes", data);
    }

    static LineNotes load(CompoundTag file) {
        var out = new LineNotes();
        var data = file.getCompound("notes");
        for (var key : data.getAllKeys()) {
            try {
                out.annotate(Integer.parseInt(key), data.getString(key));
            } catch (NumberFormatException ignored) {
                // A malformed line number cannot discard the file's author or the other notes.
            }
        }
        return out;
    }
}
