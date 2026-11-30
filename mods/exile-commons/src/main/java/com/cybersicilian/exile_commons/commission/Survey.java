package com.cybersicilian.exile_commons.commission;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

/**
 * What a survey photo records of the room its photographer stood in (#459): the room scanner's verdict, stamped on
 * the photo when it is taken, so a builder can judge a room from its picture without walking there.
 *
 * @param room  the room type the Commons rules give it ("kitchen"), or "unknown"
 * @param score the home score of the room, 0 when it isn't a valid room
 */
public record Survey(String room, double score, int windows, int light, int doors, int volume,
                     Map<String, Integer> furniture, Set<String> work) {
    public static final String TAG = "exile_survey";

    public Survey {
        furniture = Map.copyOf(furniture);
        work = Set.copyOf(work);
    }

    /** Scans the room around {@code at}; empty when it isn't enclosed (outdoors, or too big for the scanner). */
    public static Optional<Survey> of(Level level, BlockPos at) {
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(level), new Pos(at.getX(), at.getY(), at.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!room.enclosed()) return Optional.empty();
        RoomSummary summary = RoomSummaries.of(level, room);
        RoomType type = RoomTypeRules.classify(summary).best();
        return Optional.of(new Survey(type.id(), HomeScore.roomScore(room, 0), summary.windows(), summary.light(),
                summary.doors(), summary.volume(), summary.furniture(), summary.workBlocks()));
    }

    /** The survey as the rules' brief judge reads it. */
    public com.cybersicilian.exile.rules.commission.Brief.Room asRoom() {
        return new com.cybersicilian.exile.rules.commission.Brief.Room(room, score, windows, light, furniture, work);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("room", room);
        t.putDouble("score", score);
        t.putInt("windows", windows);
        t.putInt("light", light);
        t.putInt("doors", doors);
        t.putInt("volume", volume);
        CompoundTag f = new CompoundTag();
        furniture.forEach(f::putInt);
        t.put("furniture", f);
        ListTag w = new ListTag();
        work.forEach(b -> w.add(StringTag.valueOf(b)));
        t.put("work", w);
        return t;
    }

    public static Optional<Survey> load(CompoundTag t) {
        if (!t.contains("room", Tag.TAG_STRING)) return Optional.empty();
        Map<String, Integer> furniture = new HashMap<>();
        CompoundTag f = t.getCompound("furniture");
        for (String k : f.getAllKeys()) furniture.put(k, f.getInt(k));
        Set<String> work = new HashSet<>();
        for (Tag b : t.getList("work", Tag.TAG_STRING)) work.add(b.getAsString());
        return Optional.of(new Survey(t.getString("room"), t.getDouble("score"), t.getInt("windows"), t.getInt("light"),
                t.getInt("doors"), t.getInt("volume"), furniture, work));
    }
}
