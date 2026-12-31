package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern.Cell;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Existing buildings and commissioned defenses survey the blocks in place. Older saves have
 * no per-cell records. On their first complete survey remember only displaced material IDs
 * that actually occupied the old positions. Hammer-formed machines already save originals.
 * These exceptions never enter search, construction orders, repair choices or tooltips.
 */
public final class SavedMaterials {
    private static final String KEY = "installed_materials";
    private final Map<Long, String> retained = new HashMap<>();
    private boolean pending;
    private String site = "";

    private static final class History {
        static final Map<ResourceLocation, MultiblockPattern> PATTERNS = read();
        private static Map<ResourceLocation, MultiblockPattern> read() {
            var result = new HashMap<ResourceLocation, MultiblockPattern>();
            try (var stream = Objects.requireNonNull(SavedMaterials.class.getResourceAsStream(
                    "/exile_core/compat/standing_sites.json"));
                 var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(e -> {
                    var id = ResourceLocation.parse(e.getKey());
                    result.put(id, MultiblockDefinition.parse(id, e.getValue().getAsJsonObject()).pattern());
                });
            } catch (IOException ex) {
                throw new IllegalStateException("Could not read prior construction materials", ex);
            }
            return Map.copyOf(result);
        }
    }

    public void clear() {
        retained.clear();
        pending = false;
        site = "";
    }

    public void load(CompoundTag tag, boolean commissioned) {
        clear();
        // During repairs a controller can temporarily be unformed. Keep its remaining
        // recorded cells but never issue new exceptions to an unformed controller.
        if (!tag.contains(KEY)) {
            pending = commissioned;
            return;
        }
        var saved = tag.getCompound(KEY);
        site = saved.getString("site");
        for (Tag raw : saved.getList("cells", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            retained.put(row.getLong("offset"), row.getString("block"));
        }
    }

    public void save(CompoundTag tag) {
        // Saving again while a neighbouring chunk is still absent must not consume the old receipt.
        if (pending) { tag.remove(KEY); return; }
        var saved = new CompoundTag();
        if (!retained.isEmpty()) {
            saved.putString("site", site);
            var cells = new ListTag();
            retained.forEach((offset, block) -> {
                var row = new CompoundTag();
                row.putLong("offset", offset);
                row.putString("block", block);
                cells.add(row);
            });
            saved.put("cells", cells);
        }
        tag.put(KEY, saved);
    }

    private static long key(Cell cell) {
        return BlockPos.asLong(cell.dx(), cell.dy(), cell.dz());
    }

    public boolean allows(Cell cell, BlockInfo actual) {
        return !retained.isEmpty() && actual.id().equals(retained.get(key(cell)));
    }

    public boolean active() { return pending || !retained.isEmpty(); }

    /** Called only after the controller or fort has checked the full bounds. Returns whether to save. */
    public boolean survey(ServerLevel level, BlockPos origin, MultiblockDefinition definition,
                          int turn, Function<Cell, BlockInfo> read) {
        if (!active()) return false;
        String location = level.dimension().location() + "/" + origin.asLong() + "/" + definition.id() + "/" + turn;
        return survey(location, definition, turn, read, History.PATTERNS.get(definition.id()));
    }

    boolean survey(String location, MultiblockDefinition definition, int turn,
                   Function<Cell, BlockInfo> read, MultiblockPattern old) {
        var pattern = definition.pattern();
        if (!active()) return false;
        if ((!pending && !site.equals(location)) || old == null || old.controller() != pattern.controller()
                || !old.layers().equals(pattern.layers())) {
            clear();
            return true;
        }
        var next = new HashMap<Long, String>();
        for (var cell : pattern.cells(turn)) {
            if (!pending && !retained.containsKey(key(cell))) continue;
            var choices = old.keys().get(cell.key());
            if (choices == null || choices.contains(BlockMatcher.ANY)) continue;
            var block = read.apply(cell);
            if (block.isAir() || !BlockMatcher.anyMatches(choices, block)
                    || BlockMatcher.anyMatches(pattern.keys().get(cell.key()), block)) continue;
            if (pending || allows(cell, block)) next.put(key(cell), block.id());
        }
        boolean changed = pending || !retained.equals(next);
        pending = false;
        site = location;
        if (changed) {
            retained.clear();
            retained.putAll(next);
        }
        return changed;
    }
}
