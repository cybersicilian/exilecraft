package com.cybersicilian.exile_tinkers.assembly.client;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Predicate;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.PalettedPermutations;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder.Vertex;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;

/** Offline replay of packed chunk output and all resolved inlay pixels. No GL context or client. */
public class CheckNative {
    static void menus() {
        var delegate = (net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader)(id, res, ctor) -> {
            throw new IllegalStateException("forwarded");
        };
        var filtered = com.cybersicilian.exile_core.client.perf.PanoramaCopies.filter(delegate);
        for (String name : List.of("quark", "ascended_quark", "other")) {
            for (String source : List.of("mod/"+name, "file/override.zip")) {
                var res = new net.minecraft.server.packs.resources.Resource(
                        com.cybersicilian.exile_core.client.perf.InstalledAssets.pack(source), () -> null);
                for (String suffix : List.of("0","1","2","3","4","5","6","00","0_alt")) {
                    var id = ResourceLocation.parse(name+":misc/panorama/panorama_"+suffix);
                    boolean skipped = false;
                    try {skipped = filtered.loadSprite(id,res)==null;}
                    catch (IllegalStateException expected) {assert expected.getMessage().equals("forwarded");}
                    assert skipped == (!name.equals("other") && source.startsWith("mod/") && suffix.matches("[0-5]"));
                }
            }
        }
        System.setProperty("exilecraft.optimize.panoramaCopies","false");
        assert com.cybersicilian.exile_core.client.perf.PanoramaCopies.filter(delegate)==delegate;
        System.clearProperty("exilecraft.optimize.panoramaCopies");
    }
    public static void main(String[] args) throws Exception {
        if (!CheckNative.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        menus();
        for (int count : new int[]{8192,16384}) mesh(count);
        Map<String,byte[]> assets = new HashMap<>();
        Set<ResourceLocation> trims = new HashSet<>();
        List<Path> paths = new ArrayList<>(List.of(Path.of(args[1])));
        try (var mods = Files.list(Path.of(args[0]))) {
            mods.filter(p -> p.toString().endsWith(".jar")).forEach(paths::add);
        }
        String atlas = "assets/minecraft/atlases/armor_trims.json";
        for (var file : paths) try (var zip = new ZipFile(file.toFile())) {
            if (zip.getEntry(atlas) == null) continue;
            try (var reader = new InputStreamReader(zip.getInputStream(zip.getEntry(atlas)))) {
                for (var source : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("sources")) {
                    var obj = source.getAsJsonObject();
                    if (!obj.has("permutations")) continue;
                    for (var texture : obj.getAsJsonArray("textures"))
                        for (var key : obj.getAsJsonObject("permutations").keySet())
                            trims.add(ResourceLocation.parse(texture.getAsString()).withSuffix("_"+key));
                }
            }
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var e = entries.nextElement();
                String n = e.getName();
                if (!n.startsWith("assets/") || !n.endsWith(".png") || !n.contains("/textures/trims/")) continue;
                try (var input = zip.getInputStream(e)) {
                    assets.put(n, input.readAllBytes());
                }
            }
        }
        PalettedPermutations source;
        try (var zip = new ZipFile(paths.stream().filter(p -> p.endsWith("exile_tinkers.jar")).findFirst().orElseThrow().toFile());
             var reader = new InputStreamReader(zip.getInputStream(zip.getEntry(atlas)))) {
            var spec = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("sources").get(0);
            source = PalettedPermutations.CODEC.codec().parse(JsonOps.INSTANCE, spec).getOrThrow();
        }
        var sheet = ResourceLocation.parse("minecraft:textures/atlas/armor_trims.png");
        assert !InlayAtlas.enabled(InlayAtlas.KEY);
        System.setProperty("exilecraft.optimize.inlays", "false");
        assert !InlayAtlas.enabled(sheet);
        System.clearProperty("exilecraft.optimize.inlays");
        var pack = InstalledAssets.pack("mod/exile_tinkers");
        var resources = (ResourceManager)Proxy.newProxyInstance(CheckNative.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, params) -> {
                    if (!method.getName().equals("getResource")) throw new AssertionError(method);
                    var id = (ResourceLocation)params[0];
                    var png = Objects.requireNonNull(assets.get("assets/"+id.getNamespace()+"/"+id.getPath()), id::toString);
                    return Optional.of(new Resource(pack, () -> new ByteArrayInputStream(png)));
                });
        try (var pool = Executors.newFixedThreadPool(2)) {
            var eager = SpriteLoader.runSpriteSuppliers(null, factories(source, resources), pool).join();
            assert eager.size() == 3024;
            var jobs = factories(source, resources);
            var extra = sprite(ResourceLocation.parse("other:test"), new NativeImage(64,32,true));
            jobs.add(loader -> extra);
            jobs.add(loader -> null);
            var result = InlayAtlas.load(jobs, tasks -> SpriteLoader.runSpriteSuppliers(null, tasks, pool)
                    .thenApply(loaded -> {
                        assert loaded.equals(List.of(extra)) : loaded.size();
                        return loaded;
                    })).toCompletableFuture().join();
            assert result.size() == 2 && result.getFirst() == extra;
            try (extra; InlayAtlas bank = (InlayAtlas)result.getLast()) {
                compare(bank, eager);
            }
            fallbacks(factories(source, resources));
        }
        System.out.printf("Declared trim atlas %s -> %s%n",pack(trims,false),pack(trims,true));
    }

    static List<Function<SpriteResourceLoader,SpriteContents>> factories(PalettedPermutations source, ResourceManager resources) {
        var jobs = new ArrayList<Function<SpriteResourceLoader,SpriteContents>>();
        source.run(resources, new SpriteSource.Output() {
            public void add(ResourceLocation id, SpriteSource.SpriteSupplier factory) { jobs.add(factory); }
            public void removeAll(Predicate<ResourceLocation> filter) { throw new AssertionError(); }
        });
        return jobs;
    }

    static void compare(InlayAtlas bank, List<SpriteContents> eager) throws Exception {
        var field = InlayAtlas.class.getDeclaredField("images");
        field.setAccessible(true);
        var images = (Map<?,?>)field.get(bank);
        assert images.size() == eager.size();
        long pixels=0, bytes=0, bases=0;
        for (var reference : eager) {
            var id = reference.name();
            var data = (InlayAtlas.Pixels)images.get(id);
            bytes += 6L * data.offsets().length;
            bases += 4L * reference.width() * reference.height();
            try (reference; var sparse = data.expand(id)) {
                sparse.increaseMipLevel(4);
                reference.increaseMipLevel(4);
                for (int i=0;i<=4;i++) {
                    int[] a = sparse.byMipLevel[i].getPixelsRGBA();
                    assert Arrays.equals(a,reference.byMipLevel[i].getPixelsRGBA()) : id;
                    pixels+=a.length;
                }
            }
        }
        bank.increaseMipLevel(4);
        var first = bank.resolve(eager.getFirst().name());
        assert first != null && first == bank.resolve(eager.getFirst().name());
        assert bank.resolve(InlayAtlas.KEY) == null;
        assert pixels == 8249472 && bases == 24772608 && bytes == 590436;
        System.out.printf("Compact=%s inlays %d, pixels %d, sparse %d B, joined native variant bases %d -> 0 B%n",
                Boolean.getBoolean("exilecraft.compact"),eager.size(),pixels,bytes,bases);
    }

    static void fallbacks(List<Function<SpriteResourceLoader,SpriteContents>> jobs) {
        var failed = jobs.removeFirst();
        var first = (PalettedPermutations.PalettedSpriteSupplier)jobs.removeFirst();
        for (var job : jobs) ((SpriteSource.SpriteSupplier)job).discard();
        var failure = new IllegalArgumentException("failed sprite");
        var aborted = InlayAtlas.load(List.of(failed, loader -> { throw failure; }),
                tasks -> SpriteLoader.runSpriteSuppliers(null, tasks, Runnable::run)).toCompletableFuture();
        try {
            aborted.join();
            throw new AssertionError("failed load published a partial bank");
        } catch (java.util.concurrent.CompletionException expected) {
            assert expected.getCause() == failure : expected;
        }
        var id = first.permutationLocation();
        try (var marker = sprite(InlayAtlas.KEY, new NativeImage(64,32,true));
             var custom = sprite(id.withSuffix("_test"), new NativeImage(64,32,true))) {
            var result = InlayAtlas.load(List.of(first, loader -> marker, loader -> custom),
                    tasks -> SpriteLoader.runSpriteSuppliers(null, tasks, Runnable::run)).toCompletableFuture().join();
            assert result.size() == 3 && result.contains(marker) && result.contains(custom);
            try (var restored = result.stream().filter(s -> s.name().equals(id)).findFirst().orElseThrow()) {
                assert restored.getClass() == SpriteContents.class;
            }
            var dense = custom.getOriginalImage();
            dense.fillRect(0,0,64,8,-1);
            dense.setPixelRGBA(63,31,0x00abcdef);
            assert InlayAtlas.Pixels.read(custom) == null;
            dense.setPixelRGBA(0,0,0);
            try (var copy = InlayAtlas.Pixels.read(custom).expand(custom.name())) {
                assert Arrays.equals(copy.getOriginalImage().getPixelsRGBA(),dense.getPixelsRGBA());
            }
        }
    }
    static SpriteContents sprite(ResourceLocation id,NativeImage img) {
        return new SpriteContents(id,new FrameSize(64,32),img,ResourceMetadata.EMPTY);
    }
    record Tile(int width,int height,ResourceLocation name) implements Stitcher.Entry {}
    static String pack(Set<ResourceLocation> trims,boolean lazy) {
        var stitch = new Stitcher<Tile>(16384,16384,4);
        stitch.registerSprite(new Tile(16,16,ResourceLocation.parse("missingno")));
        if (lazy) stitch.registerSprite(new Tile(16,16,InlayAtlas.KEY));
        for (var id:trims) if (!lazy || !InlayAtlas.owned(id)) stitch.registerSprite(new Tile(64,32,id));
        stitch.stitch();
        return stitch.getWidth()+"x"+stitch.getHeight();
    }
    static void mesh(int start) {
        var type = new CompactChunkVertex();
        var a = new ChunkMeshBufferBuilder(type,131072);
        var b = new ChunkMeshBufferBuilder(type,start);
        try {
            var quad = Vertex.uninitializedQuad();
            for (int pass=0;pass<2;pass++) {
                a.start(pass); b.start(pass);
                assert a.isEmpty() && b.isEmpty();
                for (int i=1;i<=32769;i++) {
                    for (int j=0;j<4;j++) Vertex.writeVertex(quad[j],i%16,j%2,j/2,0xffaaff00,0.75f,j%2,j/2,i);
                    a.push(quad,3); b.push(quad,3);
                    if (i%2048<=1 || i%2048==2047) assert a.count()==b.count() && a.slice().equals(b.slice());
                }
            }
            System.out.println("Sodium start "+start+" matched 2 x "+a.count()+" vertices including regrowth");
        } finally {a.destroy(); b.destroy();}
    }
}
