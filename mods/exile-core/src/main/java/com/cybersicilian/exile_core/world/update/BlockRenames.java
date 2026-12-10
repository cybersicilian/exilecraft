package com.cybersicilian.exile_core.world.update;

import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Rewrites a stored chunk's blocks from cut mods to their replacements before the chunk is deserialised (#1569), as a
 * world update's {@code rename_blocks} says ({@link com.cybersicilian.exile.rules.world.WorldUpdateLedger#renames}).
 * Without it NeoForge drops a palette entry whose block is no longer registered, so the block loads as air. Only the
 * section palettes' {@code Name} strings change (a block's {@code Properties} carry over where the new block has the
 * same ones; the rest take their defaults as the chunk loads), and a block entity whose {@code id} is renamed too.
 */
final class BlockRenames {
    private BlockRenames() {}

    /** Renames in place; returns how many palette entries and block entities changed. */
    static int apply(CompoundTag chunk, Map<String, String> renames) {
        int changed = 0;
        ListTag sections = chunk.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sections.size(); i++) {
            CompoundTag states = sections.getCompound(i).getCompound("block_states");
            ListTag palette = states.getList("palette", Tag.TAG_COMPOUND);
            for (int j = 0; j < palette.size(); j++) changed += rename(palette.getCompound(j), "Name", renames);
        }
        ListTag entities = chunk.getList("block_entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entities.size(); i++) changed += rename(entities.getCompound(i), "id", renames);
        return changed;
    }

    private static int rename(CompoundTag tag, String key, Map<String, String> renames) {
        String to = renames.get(tag.getString(key));
        if (to == null) return 0;
        tag.putString(key, to);
        return 1;
    }
}
