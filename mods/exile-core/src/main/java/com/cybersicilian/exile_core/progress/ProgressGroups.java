package com.cybersicilian.exile_core.progress;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Nodes shared by a group ({@code "shared": "town"} in a tab source, #262): earning one closes it for every member of
 * the player's group of that kind, online now or on their next login. A mod names its kind with {@link #register} (a
 * function from a player to their group's id, empty when they have none); Exile Commons names {@code town}. Members
 * are whoever the resolver has put in the group; joining merges both sides, so what either had earned is closed for all.
 * The record is a SavedData in the overworld; the nodes' own progress stays each player's advancements.
 */
public final class ProgressGroups extends SavedData {
    private static final String NAME = "exile_core_progress_groups";
    private static final Map<String, Function<ServerPlayer, Optional<String>>> KINDS = new ConcurrentHashMap<>();

    private record Group(Set<UUID> members, Set<ResourceLocation> earned) {}

    private final Map<String, Group> groups = new LinkedHashMap<>();   // "kind/id" to the group

    /** Names a kind of group: {@code resolver} gives the id of the player's group of it, or empty. */
    public static void register(String kind, Function<ServerPlayer, Optional<String>> resolver) {
        KINDS.put(kind, resolver);
    }

    static ProgressGroups get(ServerPlayer player) {
        return player.server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(ProgressGroups::new, ProgressGroups::load, null), NAME);
    }

    /** The player earned {@code node}: if it is shared, close it for the rest of their group. */
    static void earned(ServerPlayer player, ResourceLocation node) {
        String kind = ProgressTabs.INSTANCE.sharedKind(node);
        if (kind == null) return;
        Optional<String> id = resolve(player, kind);
        if (id.isEmpty()) return;
        ProgressGroups data = get(player);
        Group g = data.group(kind, id.get());
        boolean joined = g.members().add(player.getUUID());
        if (!g.earned().add(node) && !joined) return;
        data.setDirty();
        for (UUID m : g.members()) {
            ServerPlayer other = player.server.getPlayerList().getPlayer(m);
            if (other != null && other != player) award(other, node);
        }
    }

    /** Joins the player to their groups (bringing what they had earned) and closes what the group has earned. */
    static void sync(ServerPlayer player) {
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        for (String kind : KINDS.keySet()) {
            Optional<String> id = resolve(player, kind);
            if (id.isEmpty()) continue;
            ProgressGroups data = get(player);
            Group g = data.group(kind, id.get());
            if (g.members().add(player.getUUID())) {
                data.setDirty();
                for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) {
                    for (ResourceLocation n : t.nodes()) {
                        if (kind.equals(t.shared().get(n)) && Progress.has(player, n)) g.earned().add(n);
                    }
                }
            }
            for (ResourceLocation n : Set.copyOf(g.earned())) if (!Progress.has(player, n)) award(player, n);
        }
    }

    private static Optional<String> resolve(ServerPlayer player, String kind) {
        var r = KINDS.get(kind);
        return r == null ? Optional.empty() : r.apply(player);
    }

    private static void award(ServerPlayer player, ResourceLocation node) {
        AdvancementHolder adv = player.server.getAdvancements().get(node);
        if (adv == null) return;
        var progress = player.getAdvancements().getOrStartProgress(adv);
        for (String c : copy(progress.getRemainingCriteria())) {
            player.getAdvancements().award(adv, c);
        }
    }

    private static Set<String> copy(Iterable<String> it) {
        Set<String> out = new HashSet<>();
        it.forEach(out::add);
        return out;
    }

    private Group group(String kind, String id) {
        return groups.computeIfAbsent(kind + "/" + id, k -> new Group(new HashSet<>(), new HashSet<>()));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        groups.forEach((key, g) -> {
            CompoundTag t = new CompoundTag();
            t.putString("key", key);
            ListTag members = new ListTag(), earned = new ListTag();
            g.members().forEach(u -> members.add(NbtUtils.createUUID(u)));
            g.earned().forEach(n -> earned.add(StringTag.valueOf(n.toString())));
            t.put("members", members);
            t.put("earned", earned);
            list.add(t);
        });
        tag.put("groups", list);
        return tag;
    }

    private static ProgressGroups load(CompoundTag tag, HolderLookup.Provider registries) {
        ProgressGroups data = new ProgressGroups();
        for (Tag e : tag.getList("groups", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Group g = new Group(new HashSet<>(), new HashSet<>());
            t.getList("members", Tag.TAG_INT_ARRAY).forEach(m -> g.members().add(NbtUtils.loadUUID(m)));
            t.getList("earned", Tag.TAG_STRING).forEach(n -> {
                ResourceLocation rl = ResourceLocation.tryParse(n.getAsString());
                if (rl != null) g.earned().add(rl);
            });
            data.groups.put(t.getString("key"), g);
        }
        return data;
    }
}
