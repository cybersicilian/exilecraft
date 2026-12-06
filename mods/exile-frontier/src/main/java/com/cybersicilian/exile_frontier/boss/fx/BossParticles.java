package com.cybersicilian.exile_frontier.boss.fx;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Every boss's own particles (Ian, 2026-12-03: "particle effects should be bespoke for bosses too"). A boss's set is
 * {@code assets/exile_frontier/boss_particles/<boss>.json}; each particle in it is registered here at startup as
 * {@code exile_frontier:<boss>/<name>}, a plain particle type, so a clip's effects file names it like any other
 * {@code /particle} argument and a server sends it with {@code sendParticles(BossParticles.of("<boss>").get("<name>"),
 * ...)}. A new boss brings its set as data (the file, its sprites and their descriptions, written by
 * {@code tools/textures/boss_particles.py}); nothing here changes. The client's {@code BossParticle} draws them all.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class BossParticles {
    private static final String DIR = "boss_particles";
    private static final Map<ResourceLocation, SimpleParticleType> TYPES = new ConcurrentHashMap<>();
    private static Map<ResourceLocation, ParticleLook> looks;

    private BossParticles() {
    }

    /** One boss's set, for a server to send its particles by name. */
    public record Set(String boss) {
        /** This boss's particle {@code name}; it fails loudly when the set has no such particle. */
        public SimpleParticleType get(String name) {
            return type(ExileFrontier.id(boss + "/" + name));
        }
    }

    public static Set of(String boss) {
        return new Set(boss);
    }

    /** Every boss particle and its look, by id, in file order (read once). */
    public static synchronized Map<ResourceLocation, ParticleLook> looks() {
        if (looks == null) looks = Collections.unmodifiableMap(load());
        return looks;
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.PARTICLE_TYPE, helper -> looks().forEach((id, look) ->
                helper.register(id, new SimpleParticleType(look.far()))));
    }

    private static SimpleParticleType type(ResourceLocation id) {
        return TYPES.computeIfAbsent(id, key -> {
            ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.get(key);
            if (!(type instanceof SimpleParticleType simple) || !looks().containsKey(key)) {
                throw new IllegalStateException("No boss particle " + key + " (assets/" + ExileFrontier.MOD_ID + "/"
                        + DIR + "/" + key.getPath().split("/")[0] + ".json)");
            }
            return simple;
        });
    }

    private static Map<ResourceLocation, ParticleLook> load() {
        Map<ResourceLocation, ParticleLook> out = new LinkedHashMap<>();
        var file = ModList.get() == null ? null : ModList.get().getModFileById(ExileFrontier.MOD_ID);
        Path dir = file == null ? null : file.getFile().findResource("assets", ExileFrontier.MOD_ID, DIR);
        if (dir == null || !Files.isDirectory(dir)) {
            ExileFrontier.LOG.error("Boss particles: no {} folder in the mod's assets", DIR);
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : files.filter(f -> f.getFileName().toString().endsWith(".json")).sorted().toList()) {
                String boss = p.getFileName().toString().replaceFirst("\\.json$", "");
                try (var r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                    JsonObject set = JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("particles");
                    for (String name : set.keySet()) {
                        out.put(ExileFrontier.id(boss + "/" + name), ParticleLook.read(set.getAsJsonObject(name)));
                    }
                } catch (RuntimeException e) {
                    ExileFrontier.LOG.error("Boss particles: can't read {}", p, e);
                }
            }
        } catch (IOException e) {
            ExileFrontier.LOG.error("Boss particles: can't list {}", dir, e);
        }
        return out;
    }
}
