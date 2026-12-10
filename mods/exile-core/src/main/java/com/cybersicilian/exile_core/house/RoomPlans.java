package com.cybersicilian.exile_core.house;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * What a room was built for, where the plan of the structure it stands in says so (#1686): a faction capital's rooms
 * are planned as a throne hall, a kitchen, a library. A mod that generates such rooms registers a {@link Lookup} (as
 * {@link Buildings#known} does for buildings); the room typer (Exile Commons') adopts the planned type, a room type id,
 * for the room at a place. Empty where no plan speaks, so every other room is typed by what is in it.
 */
public final class RoomPlans {
    /** The planned room type id at a place, or empty. */
    @FunctionalInterface
    public interface Lookup {
        Optional<String> at(ServerLevel level, BlockPos pos);
    }

    private static final List<Lookup> LOOKUPS = new CopyOnWriteArrayList<>();

    private RoomPlans() {
    }

    public static void known(Lookup lookup) {
        LOOKUPS.add(lookup);
    }

    /** The first plan's type for the room at {@code pos}; asked on the server thread of a loaded place only. */
    public static Optional<String> at(ServerLevel level, BlockPos pos) {
        if (LOOKUPS.isEmpty() || !level.getServer().isSameThread() || !level.isLoaded(pos)) return Optional.empty();
        for (Lookup l : LOOKUPS) {
            Optional<String> type = l.at(level, pos);
            if (type.isPresent()) return type;
        }
        return Optional.empty();
    }

    /**
     * The planned type of the room within {@code bounds} (inclusive {minX, minY, minZ, maxX, maxY, maxZ}, the room
     * typer's) in a dimension of the running server: read at the middle of its lowest layer, on its floor.
     */
    public static Optional<String> of(@Nullable String dimension, @Nullable int[] bounds) {
        if (LOOKUPS.isEmpty() || dimension == null || bounds == null || bounds.length < 6) return Optional.empty();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        ServerLevel level = server == null || id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) return Optional.empty();
        return at(level, new BlockPos(Math.floorDiv(bounds[0] + bounds[3], 2), bounds[1], Math.floorDiv(bounds[2] + bounds[5], 2)));
    }
}
