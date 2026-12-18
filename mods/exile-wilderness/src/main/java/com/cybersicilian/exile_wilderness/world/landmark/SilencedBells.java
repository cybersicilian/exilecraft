package com.cybersicilian.exile_wilderness.world.landmark;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The alarm bells a level's wardens no longer ring (docs/defences.md, "The alarm"): the post of every warden who has
 * died, kept with the level. A garrison that was told its warden's post asks here, so the rule holds however far the
 * warden's keep is from the wall a defender stands on, and whether or not his keep is loaded.
 */
public final class SilencedBells extends SavedData {
    private static final String NAME = "exile_silenced_bells";
    private final LongSet posts = new LongOpenHashSet();

    private static SilencedBells of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(SilencedBells::new, SilencedBells::load), NAME);
    }

    private static SilencedBells load(CompoundTag tag, HolderLookup.Provider registries) {
        SilencedBells bells = new SilencedBells();
        for (long post : tag.getLongArray("posts")) {
            bells.posts.add(post);
        }
        return bells;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("posts", posts.toLongArray());
        return tag;
    }

    /** Whether the warden posted here has died. */
    public static boolean silenced(ServerLevel level, BlockPos post) {
        return of(level).posts.contains(post.asLong());
    }

    /** The warden posted here has died: his bell is not rung again. */
    public static void silence(ServerLevel level, BlockPos post) {
        SilencedBells bells = of(level);
        if (bells.posts.add(post.asLong())) {
            bells.setDirty();
        }
    }
}
