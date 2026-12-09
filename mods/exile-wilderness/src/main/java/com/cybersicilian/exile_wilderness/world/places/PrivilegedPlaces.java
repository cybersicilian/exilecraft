package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Privileged;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * The overworld's privileged places (docs/grove-of-einhar.md § A privileged place), read from
 * {@code data/exile_wilderness/geography/privileged.json} as the overworld loads. The ring layer
 * ({@code RingInstaller}) reads them first and installs the lookup on the map's ball, so worldgen threads and the
 * location tag ({@link PlaceDiscovery}) share one answer; {@link Places} holds their names in the register.
 */
public final class PrivilegedPlaces {
    static final ResourceLocation DATA = ExileWilderness.id("geography/privileged.json");

    private static volatile List<Privileged> places = List.of();
    private static volatile Privileged.Lookup lookup = Privileged.Lookup.NONE;

    private PrivilegedPlaces() {
    }

    /** Reads the list from the server's data (the jar's file, or a datapack's copy); none when it is missing or bad. */
    public static List<Privileged> load(ResourceManager resources) {
        Optional<Resource> res = resources.getResource(DATA);
        List<Privileged> read = List.of();
        if (res.isPresent()) {
            try (Reader r = res.get().openAsReader()) {
                read = Privileged.parse(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception ex) {
                ExileWilderness.LOGGER.error("Can't read {}: the overworld has no privileged places.", DATA, ex);
            }
        }
        places = read;
        return read;
    }

    /** Lays the places on the map's ball (0: a flat map), once its sphere is known. */
    public static Privileged.Lookup install(double sphereRadius) {
        Privileged.Lookup l = new Privileged.Lookup(places, sphereRadius);
        lookup = l;
        for (Privileged p : places) {
            ExileWilderness.LOGGER.info("Privileged place: {} at ({}, {}), {} blocks round{}", p.name(), p.x(), p.z(),
                    p.radius(), p.biome() == null ? "" : ", its land " + p.biome());
        }
        return l;
    }

    /** The places as last read. */
    public static List<Privileged> places() {
        return places;
    }

    /** The privileged place holding (x, z) in the overworld, if any. */
    public static Optional<Privileged> at(int x, int z) {
        return lookup.at(x + 0.5, z + 0.5);
    }
}
