package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.character.Characters;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Which character assembled each Create train (#1676), so a scheduled stop trains that character's Logistics and not
 * whichever sleeper of the account is awake. Create's own {@code train.owner} stays the account UUID: Create sends its
 * status messages and train-map names by it. Filled from {@code mixin.compat.create.TrainBuilderMixin}; holds no
 * Create types.
 */
public final class TrainBuilders extends SavedData {
    static final String NAME = "exile_core_train_builders";

    private final Map<UUID, UUID> builders = new HashMap<>();

    static TrainBuilders get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(TrainBuilders::new, TrainBuilders::load, null), NAME);
    }

    /** Create assembled train {@code train} for {@code account}: the account's awake character built it. */
    public static void built(MinecraftServer server, UUID train, @Nullable UUID account) {
        ServerPlayer p = account == null ? null : server.getPlayerList().getPlayer(account);   // the assembler, online
        if (p == null) return;
        TrainBuilders data = get(server);
        data.builders.put(train, Characters.id(p));
        data.setDirty();
    }

    /** Create removed train {@code train} (disassembled or destroyed). */
    public static void removed(MinecraftServer server, UUID train) {
        TrainBuilders data = get(server);
        if (data.builders.remove(train) != null) data.setDirty();
    }

    /**
     * The character who built {@code train}; for a train assembled before this record, its {@code owner} (the
     * account UUID, which is the first character's id).
     */
    static @Nullable UUID builder(MinecraftServer server, @Nullable UUID train, @Nullable UUID owner) {
        UUID b = train == null ? null : get(server).builders.get(train);
        return b != null ? b : owner;
    }

    private static TrainBuilders load(CompoundTag tag, HolderLookup.Provider registries) {
        TrainBuilders data = new TrainBuilders();
        for (Tag t : tag.getList("trains", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            if (e.hasUUID("train") && e.hasUUID("builder")) data.builders.put(e.getUUID("train"), e.getUUID("builder"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        builders.forEach((train, builder) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("train", train);
            e.putUUID("builder", builder);
            list.add(e);
        });
        tag.put("trains", list);
        return tag;
    }
}
