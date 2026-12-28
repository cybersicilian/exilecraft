package com.cybersicilian.exile_core.client.perf;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** Directory-source model only. Keep the same sprite IDs in both profiles. */
final class AtlasRowInputs {
    public static void main(String[] args) throws Exception {
        var profiles = PerfProfiles.parse(JsonParser.parseString(Files.readString(Path.of(args[1]))).getAsJsonObject());
        var source = SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));
        var standard = PanoramaCopies.filter(CompactSprites.wrap(source, profiles, false));
        var test = PanoramaCopies.filter(CompactSprites.wrap(source, profiles, true));
        var files = new ArrayList<Path>();
        files.add(Path.of(args[2]));
        try (var stream = Files.list(Path.of(args[0], "mods"))) {
            files.addAll(stream.filter(p -> p.toString().endsWith(".jar")).sorted().toList());
        }
        var dirs = new TreeSet<String>();
        for (var file : files) try (var z = new ZipFile(file.toFile())) {
            var entry = z.getEntry("assets/minecraft/atlases/blocks.json");
            if (entry == null) continue;
            try (var in = z.getInputStream(entry)) {
                var atlas = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
                for (var item : atlas.getAsJsonArray("sources")) {
                    var o = item.getAsJsonObject();
                    if (o.get("type").getAsString().endsWith("directory"))
                        dirs.add(o.get("source").getAsString() + "/");
                }
            }
        }
        var ids = new TreeMap<ResourceLocation, String>();
        int skipped = 0;
        for (var file : files) try (var z = new ZipFile(file.toFile())) {
            var pack = InstalledAssets.pack("mod/" + InstalledAssets.namespace(z));
            for (var entries = z.entries(); entries.hasMoreElements();) {
                var e = entries.nextElement();
                String p = e.getName();
                if (!p.startsWith("assets/") || !p.endsWith(".png")) continue;
                var parts = p.split("/", 4);
                if (parts.length != 4 || !parts[2].equals("textures")) continue;
                var path = parts[3].substring(0, parts[3].length() - 4);
                if (dirs.stream().noneMatch(path::startsWith)) continue;
                var id = ResourceLocation.tryBuild(parts[1], path);
                if (id == null) continue;
                var meta = z.getEntry(p + ".mcmeta");
                var res = new Resource(pack, () -> z.getInputStream(e), () -> meta == null
                        ? ResourceMetadata.EMPTY : ResourceMetadata.fromJsonStream(z.getInputStream(meta)));
                try (var a = standard.loadSprite(id, res); var b = test.loadSprite(id, res)) {
                    if (a == null || b == null) {
                        skipped++;
                        continue;
                    }
                    ids.put(id, a.width() + " " + a.height() + " " + b.width() + " " + b.height());
                }
            }
        }
        if (ids.isEmpty()) throw new AssertionError("No sprites");
        try (var out = Files.newBufferedWriter(Path.of("sizes.txt"))) {
            for (var e : ids.entrySet()) out.write(e.getValue() + " " + e.getKey() + "\n");
        }
        System.out.println("rows=" + ids.size() + " skipped=" + skipped + " directories=" + dirs.size());
    }
}
