package com.cybersicilian.exile_portals.window;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** The windows whose near side is one level, saved with it. A window's matching one lives in the far level's own. */
public final class Windows extends SavedData {
    private static final String NAME = "exile_portals_windows";
    private final Map<UUID, Window> byId = new LinkedHashMap<>();

    public static Windows get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Windows::new, Windows::load, null), NAME);
    }

    public Collection<Window> all() {
        return byId.values();
    }

    @Nullable
    public Window get(UUID id) {
        return byId.get(id);
    }

    public void add(Window w) {
        byId.put(w.id(), w);
        setDirty();
    }

    @Nullable
    public Window remove(UUID id) {
        Window w = byId.remove(id);
        if (w != null) setDirty();
        return w;
    }

    /** The window here opening onto the same place as {@code w}, if one is already open. */
    @Nullable
    public Window sameOpening(Window w) {
        for (Window o : byId.values()) {
            if (o.sameOpening(w)) return o;
        }
        return null;
    }

    /** The windows carrying {@code tag}. */
    public List<Window> byTag(String tag) {
        List<Window> out = new ArrayList<>();
        for (Window w : byId.values()) {
            if (w.tag().equals(tag)) out.add(w);
        }
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Window w : byId.values()) {
            Window.CODEC.encodeStart(NbtOps.INSTANCE, w).result().ifPresent(list::add);
        }
        tag.put("windows", list);
        return tag;
    }

    public static Windows load(CompoundTag tag, HolderLookup.Provider registries) {
        Windows ws = new Windows();
        for (Tag t : tag.getList("windows", Tag.TAG_COMPOUND)) {
            Window.CODEC.parse(NbtOps.INSTANCE, t).resultOrPartial(e -> LogUtils.getLogger()
                    .warn("exile_portals: dropping an unreadable window: {}", e)).ifPresent(w -> ws.byId.put(w.id(), w));
        }
        return ws;
    }
}
