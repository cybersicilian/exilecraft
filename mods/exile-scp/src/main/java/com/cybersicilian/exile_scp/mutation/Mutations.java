package com.cybersicilian.exile_scp.mutation;

import com.cybersicilian.exile_scp.ExileScp;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Loads every mutation file ({@code data/<namespace>/exile/mutations/<id>.json}) and picks one for a spawn point. */
public final class Mutations extends SimpleJsonResourceReloadListener {
    public static final Mutations INSTANCE = new Mutations();
    private static final Map<String, Mutation> BY_ID = new LinkedHashMap<>();

    private Mutations() { super(new Gson(), "exile/mutations"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        BY_ID.clear();
        files.forEach((id, json) -> {
            try {
                BY_ID.put(id.toString(), Mutation.parse(id.toString(), json.getAsJsonObject()));
            } catch (RuntimeException e) {
                ExileScp.LOG.error("Bad mutation {}: {}", id, e.getMessage());
            }
        });
        ExileScp.LOG.info("Exile: SCP: {} mutations", BY_ID.size());
    }

    public static Collection<Mutation> all() { return BY_ID.values(); }

    /** The mutation with this id, or null (also for the empty id, the plain form). */
    public static Mutation get(String id) { return id == null || id.isEmpty() ? null : BY_ID.get(id); }

    /** The mutation a specimen of this type takes spawning at {@code pos}, or null for the plain form. */
    public static Mutation pickFor(ServerLevel level, EntityType<?> type, BlockPos pos, RandomSource random) {
        if (BY_ID.isEmpty()) return null;
        // The 4-block cell the spawn point is in, without the jitter level.getBiome adds between neighbouring cells.
        Holder<Biome> biome = level.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()),
                QuartPos.fromBlock(pos.getZ()));
        String specimen = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        BlockState below = level.getBlockState(pos.below());
        BlockState above = level.getBlockState(pos.above());
        return MutationPicker.pick(BY_ID.values(), specimen, entry -> biomeMatches(biome, entry),
                entry -> inStructure(level, pos, entry), entry -> blockMatches(below, entry) || blockMatches(above, entry),
                random.nextDouble());
    }

    private static boolean blockMatches(BlockState state, String entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry.startsWith("#") ? entry.substring(1) : entry);
        if (id == null) return false;
        return entry.startsWith("#") ? state.is(TagKey.create(Registries.BLOCK, id))
                : BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }

    private static boolean biomeMatches(Holder<Biome> biome, String entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry.startsWith("#") ? entry.substring(1) : entry);
        if (id == null) return false;
        return entry.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, id)) : biome.is(id);
    }

    private static boolean inStructure(ServerLevel level, BlockPos pos, String entry) {
        ResourceLocation id = ResourceLocation.tryParse(entry);
        if (id == null) return false;
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceKey.create(Registries.STRUCTURE, id));
        return structure != null && level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
    }
}
