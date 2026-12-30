package com.cybersicilian.exile_core.forms;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * A player's forms, kept through death: the ones Exile Core itself gives ({@code afflicted}: werewolf, vampire), the
 * ones the player had at the last check ({@code held}, so a new form is noticed once), and the two clocks the native
 * forms keep: the last feed (vampire) and the last night the beast came out (werewolf), and the night a werewolf last
 * called the change (Call the Change, #1107); and where a lich's soul is bound (Phylactery, #1109: a dimension and a
 * block, "" when unbound).
 */
public final class FormState implements INBTSerializable<CompoundTag> {
    final Set<String> afflicted = new LinkedHashSet<>();
    final Set<String> held = new LinkedHashSet<>();
    long lastFed;
    int trainingTicks;

    void fed(long time) {
        lastFed = time;
        trainingTicks = 0;
    }

    // Training saves one tenth of a thirst tick. Feeding cooldowns and witnesses use the actual time.
    boolean thirsty(long now, long duration) {
        return (now - lastFed) * 10L - trainingTicks > duration * 10L;
    }
    long lastTurnNight = -1;
    long calledNight = -1;
    String phylacteryDim = "";
    long phylactery;

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.put("afflicted", list(afflicted));
        tag.put("held", list(held));
        tag.putLong("last_fed", lastFed);
        if (trainingTicks > 0) tag.putInt("thirst_training", trainingTicks);
        tag.putLong("last_turn_night", lastTurnNight);
        tag.putLong("called_night", calledNight);
        tag.putString("phylactery_dim", phylacteryDim);
        tag.putLong("phylactery", phylactery);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        read(tag.getList("afflicted", Tag.TAG_STRING), afflicted);
        read(tag.getList("held", Tag.TAG_STRING), held);
        lastFed = tag.getLong("last_fed");
        trainingTicks = Math.max(0, tag.getInt("thirst_training"));
        lastTurnNight = tag.contains("last_turn_night") ? tag.getLong("last_turn_night") : -1;
        calledNight = tag.contains("called_night") ? tag.getLong("called_night") : -1;
        phylacteryDim = tag.getString("phylactery_dim");
        phylactery = tag.getLong("phylactery");
    }

    private static ListTag list(Set<String> ids) {
        ListTag l = new ListTag();
        for (String id : ids) l.add(StringTag.valueOf(id));
        return l;
    }

    private static void read(ListTag l, Set<String> into) {
        into.clear();
        for (Tag t : l) into.add(t.getAsString());
    }
}
