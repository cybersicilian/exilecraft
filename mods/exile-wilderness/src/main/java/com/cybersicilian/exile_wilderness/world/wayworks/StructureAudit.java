package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_core.world.gen.GradedSites;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Optional server-side evidence after dimension and pack filtering. A possible
 * start is not proof of placement. Compare with saved starts and actual gameplay. */
public final class StructureAudit {
    private StructureAudit() {}

    public static void onStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("exile.wayworks.audit")) return;
        try {
            dump(event.getServer());
        } catch (RuntimeException | IOException error) {
            ExileWilderness.LOGGER.warn("Could not write Wayworks registry audit",error);
        }
    }

    private static void dump(MinecraftServer server) throws IOException {
        var rows=new TreeSet<String>();
        for (var level : server.getAllLevels()) {
            var source=level.getChunkSource();
            String dimension=level.dimension().location().toString();
            boolean terraces=GradedSites.terraces(source.getGenerator());
            boolean scheduled=StructureStarts.enabled(source.getGenerator(),server.getStructureManager());
            for (var holder : source.getGeneratorState().possibleStructureSets()) {
                var set=holder.value();
                var placement=set.placement();
                for (var entry : set.structures()) {
                    var structure=entry.structure().value();
                    var row=new JsonObject();
                    row.addProperty("dimension",dimension);
                    row.addProperty("set",holder.unwrapKey().map(k->k.location().toString()).orElse("<inline>"));
                    row.addProperty("id",entry.structure().unwrapKey().map(k->k.location().toString()).orElse("<inline>"));
                    row.addProperty("weight",entry.weight());
                    row.addProperty("type",String.valueOf(BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type())));
                    row.addProperty("placement",String.valueOf(BuiltInRegistries.STRUCTURE_PLACEMENT.getKey(placement.type())));
                    row.addProperty("terraces",terraces);
                    if (placement instanceof RandomSpreadStructurePlacement random) {
                        row.addProperty("spacing",random.spacing());
                        row.addProperty("separation",random.separation());
                    }
                    boolean pools=scheduled && structure.getClass()==JigsawStructure.class
                            && !Boolean.getBoolean("exile.wayworks.nativePools");
                    boolean direct=pools && structure instanceof DirectPlan.Source plan
                            && plan.wayworks$direct(server.getStructureManager());
                    row.addProperty("scheduled",scheduled);
                    row.addProperty("indexed",scheduled && StructureStarts.indexable(placement));
                    row.addProperty("direct",direct);
                    String custom=scheduled ? CustomLayouts.layout(server.registryAccess(),structure) : null;
                    row.addProperty("layout",custom!=null ? custom : direct ? "direct" : pools ? "connected" : "registered");
                    rows.add(row.toString());
                }
            }
            // Decorations can generate buildings without a structure set.
            // Include inline holders as well as registered placed features.
            for (var biome : source.getGenerator().getBiomeSource().possibleBiomes()) {
                var steps=biome.value().getGenerationSettings().features();
                for (int step=0;step<steps.size();step++) for (var feature : steps.get(step)) {
                    var row=new JsonObject();
                    row.addProperty("dimension",dimension);
                    row.addProperty("feature",feature.unwrapKey().map(k->k.location().toString()).orElse("<inline>"));
                    row.addProperty("step",step);
                    var configured=feature.value().feature();
                    row.addProperty("configured",configured.unwrapKey().map(k->k.location().toString()).orElse("<inline>"));
                    row.addProperty("type",String.valueOf(BuiltInRegistries.FEATURE.getKey(configured.value().feature())));
                    rows.add(row.toString());
                }
            }
        }
        var out=server.getWorldPath(LevelResource.ROOT).resolve("wayworks-registry.jsonl");
        Files.write(out,rows);
        ExileWilderness.LOGGER.info("Wrote {} Wayworks registry records to {}",rows.size(),out);
    }
}
