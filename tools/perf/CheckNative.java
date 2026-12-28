package com.cybersicilian.exile_tinkers.assembly.client;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStreamReader;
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
        Map<String,int[]> assets = new HashMap<>();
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
                try (var input = zip.getInputStream(e); var img = NativeImage.read(NativeImage.Format.RGBA, input)) {
                    assets.put(n, img.getPixelsRGBA());
                }
            }
        }
        var eager = new ArrayList<SpriteContents>();
        long pixels=0, bytes=0;
        try (var zip = new ZipFile(paths.stream().filter(p -> p.endsWith("exile_tinkers.jar")).findFirst().orElseThrow().toFile());
             var reader = new InputStreamReader(zip.getInputStream(zip.getEntry(atlas)))) {
            var spec = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("sources").get(0).getAsJsonObject();
            int[] keys = lookup(assets, spec.get("palette_key").getAsString());
            for (var name : spec.getAsJsonArray("textures")) {
                int[] mask = lookup(assets, name.getAsString());
                assert mask.length == 2048;
                for (var metal : spec.getAsJsonObject("permutations").entrySet()) {
                    int[] palette = lookup(assets, metal.getValue().getAsString());
                    var id = ResourceLocation.parse(name.getAsString()).withSuffix("_"+metal.getKey());
                    NativeImage img = new NativeImage(64,32,true);
                    for (int i=0;i<mask.length;i++) if (mask[i]!=0) {
                        int j=0;
                        while (keys[j]!=mask[i]) j++;
                        img.setPixelRGBA(i%64,i/64,palette[j]);
                    }
                    SpriteContents full = sprite(id,img);
                    var data = Objects.requireNonNull(InlayAtlas.Pixels.read(full));
                    bytes += 6L*data.offsets().length;
                    try (var sparse = data.expand(id); var reference = sprite(id, img.mappedCopy(v -> v))) {
                        sparse.increaseMipLevel(4);
                        reference.increaseMipLevel(4);
                        for (int i=0;i<=4;i++) {
                            int[] a = sparse.byMipLevel[i].getPixelsRGBA();
                            assert Arrays.equals(a,reference.byMipLevel[i].getPixelsRGBA()) : id;
                            pixels+=a.length;
                        }
                    }
                    eager.add(full);
                }
            }
        }
        assert eager.size()==3024;
        var extra = sprite(ResourceLocation.parse("other:test"),new NativeImage(64,32,true));
        eager.add(extra);
        var sheet = ResourceLocation.parse("minecraft:textures/atlas/armor_trims.png");
        assert InlayAtlas.prepare(extra.name(), eager) == eager;
        System.setProperty("exilecraft.optimize.inlays", "false");
        assert InlayAtlas.prepare(sheet, eager) == eager;
        System.clearProperty("exilecraft.optimize.inlays");
        var dense = new NativeImage(64, 32, true);
        dense.fillRect(0,0,64,32,-1);
        try (var override = sprite(eager.getFirst().name(),dense)) {
            assert InlayAtlas.Pixels.read(override)==null;
        }
        var reduced = InlayAtlas.pack(eager);
        assert reduced.size()==2 && reduced.getFirst()==extra;
        try (extra; InlayAtlas bank=(InlayAtlas)reduced.getLast()) {
            bank.increaseMipLevel(4);
            assert bank.resolve(extra.name())==null;
            var first = bank.resolve(eager.getFirst().name());
            assert first != null && first == bank.resolve(eager.getFirst().name());
            assert InlayAtlas.pack(reduced)==reduced;
        }
        System.out.printf("Inlays %d, pixels %d, sparse payload %d B. Declared trim atlas %s -> %s%n",
                eager.size()-1,pixels,bytes,pack(trims,false),pack(trims,true));
    }

    static int[] lookup(Map<String,int[]> assets,String path) {
        var id = ResourceLocation.parse(path);
        return Objects.requireNonNull(assets.get("assets/"+id.getNamespace()+"/textures/"+id.getPath()+".png"),path);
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
