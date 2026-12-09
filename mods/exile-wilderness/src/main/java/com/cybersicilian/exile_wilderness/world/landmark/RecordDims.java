package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Puts a dimension on the place records made before #2760 (#2766). Until then a record carried no {@code dim} and reads
 * as the overworld's, yet walking into an adopted structure recorded it in any dimension, so a Nether fortress or a
 * bastion found before #2760 would show on overworld maps at its Nether x and z. An adopted structure's record (key
 * {@code <structure id>@<chunk>}) is given the dimension whose generator can place that structure, when that is one
 * dimension other than the overworld; one that could stand in several, or in the overworld, stays as it is. Our own
 * landmarks and capitals (keys are origins), villages ({@code village@}, found only where there was a geography) and
 * charted spots (charting reads in the overworld only) were overworld finds and are left alone. Once a player
 * ({@value #DONE}); a record that has a dimension is never touched, so it is safe to run again.
 */
public final class RecordDims {
    /** On the player once their old records have been placed. */
    static final String DONE = "exile_wilderness:landmark_dims";

    private RecordDims() {
    }

    /** Places the player's old records, once. Returns how many were given a dimension. */
    public static int place(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (data.getBoolean(DONE)) {
            return 0;
        }
        int moved = place(player.server, data.getCompound(LandmarkDiscovery.KEY));
        data.putBoolean(DONE, true);
        return moved;
    }

    /** Places the records in {@code all} (edited in place). Returns how many were given a dimension. */
    public static int place(MinecraftServer server, CompoundTag all) {
        Registry<Structure> registry = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int moved = 0;
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            int at = key.lastIndexOf('@');
            if (e.contains(LandmarkDiscovery.DIM) || at <= 0 || key.startsWith("village@") || key.startsWith(Charting.PREFIX)) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(key.substring(0, at));
            Structure structure = id == null ? null : registry.get(id);
            ResourceKey<Level> home = structure == null ? null : home(server, structure);
            if (home != null && home != Level.OVERWORLD) {
                e.putString(LandmarkDiscovery.DIM, home.location().toString());
                moved++;
            }
        }
        return moved;
    }

    /** The one dimension whose generator can place the structure (by its biomes), or null for none or several. */
    @Nullable
    static ResourceKey<Level> home(MinecraftServer server, Structure structure) {
        ResourceKey<Level> only = null;
        for (ServerLevel level : server.getAllLevels()) {
            Set<Holder<Biome>> possible = level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
            if (possible.stream().anyMatch(structure.biomes()::contains)) {
                if (only != null) {
                    return null;
                }
                only = level.dimension();
            }
        }
        return only;
    }
}
