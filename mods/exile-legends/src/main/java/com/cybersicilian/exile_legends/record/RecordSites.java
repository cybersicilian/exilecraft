package com.cybersicilian.exile_legends.record;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Binds the Record's site slots to real places as the world generates. Structures are placed lazily, so the hook is
 * {@link ChunkEvent.Load} limited to newly generated chunks: a structure start lives in exactly one chunk, so each
 * generated survey post, tower, workshop or village is seen once, the moment its chunk is first made, and a chunk
 * loaded from disk costs one boolean check. Which structures fill which slot is data (legends/record/sites.json).
 *
 * <p>Towns: Commons has no founding event, so every 30 seconds the job walks Commons' town list (a few dozen at
 * most) for towns it has not seen. A new town within {@link #TOWN_REACH} blocks of a bound village slot was founded
 * on that generated village, and takes the village's Record founder (stored here; Commons does not change).
 */
public final class RecordSites {
    static final int TOWN_REACH = 160;
    private static final int PENDING_CAP = 256;
    /** Starts seen before the Record was written (the spawn chunks generate before the server has started). */
    private static final List<Pending> PENDING = new ArrayList<>();

    private RecordSites() {}

    private record Pending(FoundingRecord.SiteKind kind, String dimension, BlockPos pos) {}

    static void chunkLoaded(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level)) return;
        Map<Structure, StructureStart> starts = event.getChunk().getAllStarts();
        if (starts.isEmpty()) return;
        Map<FoundingRecord.SiteKind, List<String>> table = RecordResources.SITES.table();
        if (table.isEmpty()) return;
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, StructureStart> en : starts.entrySet()) {
            if (!en.getValue().isValid()) continue;
            FoundingRecord.SiteKind kind = match(registry, en.getKey(), table);
            if (kind == null) continue;
            BlockPos at = en.getValue().getBoundingBox().getCenter();
            String dim = level.dimension().location().toString();
            RecordData data = RecordData.get(level.getServer());
            if (data.written) {
                data.bind(kind, dim, at);
            } else if (PENDING.size() < PENDING_CAP) {
                PENDING.add(new Pending(kind, dim, at));
            }
        }
    }

    private static FoundingRecord.SiteKind match(Registry<Structure> registry, Structure s,
                                                 Map<FoundingRecord.SiteKind, List<String>> table) {
        ResourceLocation id = registry.getKey(s);
        if (id == null) return null;
        String sid = id.toString();
        for (Map.Entry<FoundingRecord.SiteKind, List<String>> en : table.entrySet()) {
            for (String want : en.getValue()) {
                if (want.startsWith("#")) {
                    ResourceLocation tag = ResourceLocation.tryParse(want.substring(1));
                    if (tag != null && registry.wrapAsHolder(s).is(TagKey.create(Registries.STRUCTURE, tag))) return en.getKey();
                } else if (want.equals(sid)) {
                    return en.getKey();
                }
            }
        }
        return null;
    }

    /** Applies the starts seen before the Record existed (called right after it is written). */
    static void drainPending(MinecraftServer server) {
        RecordData data = RecordData.get(server);
        for (Pending p : PENDING) data.bind(p.kind(), p.dimension(), p.pos());
        PENDING.clear();
    }

    static void serverStopped() {
        PENDING.clear();
    }

    static void serverTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 600 != 300) return;
        RecordData data = RecordData.get(server);
        if (!data.written) return;
        for (SettlementData.Town town : SettlementData.get(server).towns()) {
            if (!data.seenTowns.add(town.settlement.id)) continue;
            data.setDirty();
            RecordData.Slot village = nearestFreeVillage(data, town);
            if (village == null) continue;
            FoundingRecord.Figure founder = data.founderOfSite(village.site.id());
            if (founder == null) continue;
            data.townFounders.put(town.settlement.id, founder.id);
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(town.dimension)));
            if (level != null) {
                ChronicleData.record(level, "record_town_remembered", town.center,
                        Map.of("town", town.settlement.name, "who", founder.name(), "site", village.key()),
                        List.of(founder.uuid(data.seed)), false);
            }
        }
    }

    private static RecordData.Slot nearestFreeVillage(RecordData data, SettlementData.Town town) {
        RecordData.Slot best = null;
        double bestD = (double) TOWN_REACH * TOWN_REACH;
        for (RecordData.Slot s : data.slots) {
            if (s.site.kind() != FoundingRecord.SiteKind.VILLAGE || !s.bound() || !town.dimension.equals(s.dimension)) continue;
            FoundingRecord.Figure f = data.founderOfSite(s.site.id());
            if (f != null && data.townFounders.containsValue(f.id)) continue;   // that village already has its town
            double d = s.pos.distSqr(town.center);
            if (d <= bestD) {
                bestD = d;
                best = s;
            }
        }
        return best;
    }
}
