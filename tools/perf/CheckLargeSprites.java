package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile.rules.perf.SpriteBudget.Coverage;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;

public final class CheckLargeSprites {
    private static final SpriteResourceLoader SOURCE = SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));
    private static final String CAP = "exilecraft.optimize.largeSprites";
    private static final String TEXTURES = "exilecraft.optimize.textures";
    private static final Map<String,long[]> totals = new TreeMap<>();
    private static volatile int sink;

    private static Coverage scalar(NativeImage image, int frame, int h) {
        int w = image.getWidth(), visible = 0, cutout = 0, solid = 0;
        for (int y = frame*h; y < (frame+1)*h; y++) for (int x = 0; x < w; x++) {
            int a = image.getPixelRGBA(x,y) >>> 24;
            if (a != 0) visible++;
            if (a >= 26) cutout++;
            if (a >= 128) solid++;
        }
        return new Coverage(w*h,visible,cutout,solid);
    }

    private static void controls(PerfProfiles profiles) throws Exception {
        var random = new Random(3709);
        try (var img = new NativeImage(512,512,false)) {
            for (int y=0; y<512; y++) for (int x=0; x<512; x++)
                img.setPixelRGBA(x,y,y==0 ? x<<24 : random.nextInt());
            for (int i=0; i<512; i++) assert scalar(img,i,1).equals(CompactSprites.coverage(img,i,1));
            for (int pass=0; pass<10; pass++) {
                long[] ns = new long[2];
                for (int j=0; j<2; j++) {
                    int mode = (j+pass)%2;
                    long start = System.nanoTime();
                    for (int k=0; k<30; k++)
                        sink = (mode==0 ? scalar(img,0,512) : CompactSprites.coverage(img,0,512)).hashCode();
                    ns[mode] = System.nanoTime()-start;
                }
                if (pass>=5) System.out.printf("mixed alpha scalar/new %.2f/%.2f ms%n",ns[0]/1e6,ns[1]/1e6);
            }
            img.fillRect(0,0,512,512,-1);
            byte[] png = img.asByteArray();
            var id = ResourceLocation.parse("fixture:block/test");
            var own = InstalledAssets.pack("mod/fixture");
            var normal = new Resource(own, () -> new ByteArrayInputStream(png));
            var override = new Resource(InstalledAssets.pack("file/pack"), normal::open);
            var animation = new Resource(own, normal::open, () -> ResourceMetadata.fromJsonStream(
                    new ByteArrayInputStream("{\"animation\":{\"width\":256,\"height\":256}}".getBytes(java.nio.charset.StandardCharsets.UTF_8))));
            System.setProperty(CAP,"true");
            var loader = CompactSprites.wrap(SOURCE,profiles,false);
            try (var a=loader.loadSprite(id,normal); var b=loader.loadSprite(id,override);
                 var c=loader.loadSprite(id,normal,SpriteContents::new); var d=loader.loadSprite(id,animation);
                 var e=loader.loadSprite(ResourceLocation.parse("fixture:gui/test"),normal)) {
                assert a.width()==256 && b.width()==512 && c.width()==512 && d.getOriginalImage().getWidth()==512 && e.width()==512;
            }
            System.setProperty(TEXTURES,"false");
            try (var saved=CompactSprites.wrap(SOURCE,profiles,false).loadSprite(id,normal)) { assert saved.width()==512; }
            System.clearProperty(TEXTURES);
            System.setProperty("exilecraft.fullAtlas","true");
            assert CompactSprites.wrap(SOURCE,profiles,false)==SOURCE;
            System.clearProperty("exilecraft.fullAtlas");
            System.clearProperty(CAP);
            var original=CompactSprites.wrap(SOURCE,profiles,true);
            System.setProperty(CAP,"true");
            try (var a=original.loadSprite(id,normal); var b=CompactSprites.wrap(SOURCE,profiles,true).loadSprite(id,normal)) {
                assert Arrays.equals(a.getOriginalImage().getPixelsRGBA(),b.getOriginalImage().getPixelsRGBA());
            }
            System.clearProperty(CAP);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckLargeSprites.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        var profiles=PerfProfiles.parse(JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject());
        controls(profiles);
        var baseline=CompactSprites.wrap(SOURCE,profiles,false);
        System.setProperty(CAP,"true");
        var candidate=CompactSprites.wrap(SOURCE,profiles,false);
        try (var files=Files.list(Path.of(args[1]))) {
            for (var path:files.filter(p->p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip=new ZipFile(path.toFile())) {
                    String ns=InstalledAssets.namespace(zip);
                    if (ns.isEmpty()) continue;
                    var pack=InstalledAssets.pack("mod/"+ns);
                    String prefix="assets/"+ns+"/textures/";
                    var entries=zip.entries();
                    while (entries.hasMoreElements()) {
                        var entry=entries.nextElement();
                        String name=entry.getName();
                        if (!name.startsWith(prefix) || !name.endsWith(".png") || zip.getEntry(name+".mcmeta")!=null) continue;
                        String file=name.substring(prefix.length(),name.length()-4);
                        if (!file.startsWith("block/") && !file.startsWith("item/")) continue;
                        var id=ResourceLocation.tryBuild(ns,file);
                        if (id==null) continue;
                        var resource=new Resource(pack,()->zip.getInputStream(entry));
                        long[] row=totals.computeIfAbsent(ns,k->new long[5]);
                        try (var a=baseline.loadSprite(id,resource); var b=candidate.loadSprite(id,resource)) {
                            int w=a.width(), h=a.height();
                            row[0]++;
                            row[1]+=4L*w*h;
                            row[2]+=4L*b.width()*b.height();
                            NativeImage ref=a.getOriginalImage();
                            if (w!=b.width() || h!=b.height()) {
                                assert Math.max(w,h)>256 && Math.min(b.width(),b.height())>=32;
                                var initial=scalar(ref,0,h);
                                assert initial.equals(CompactSprites.coverage(ref,0,h));
                                int depth=0;
                                while (w>b.width() && h>b.height()) { w/=2; h/=2; depth++; }
                                assert w==b.width() && h==b.height() && depth>0;
                                a.increaseMipLevel(depth);
                                ref=a.byMipLevel[depth];
                                assert scalar(ref,0,h).preserves(initial,true);
                                row[3]++;
                                row[4]+=4L*((long)a.width()*a.height()-(long)w*h);
                            }
                            assert Arrays.equals(ref.getPixelsRGBA(),b.getOriginalImage().getPixelsRGBA()) : id;
                        }
                    }
                }
            }
        }
        var all=new long[5];
        for (var row:totals.values()) for (int i=0;i<5;i++) all[i]+=row[i];
        System.out.println("namespaces "+totals.size());
        totals.put("TOTAL",all);
        totals.forEach((ns,row)->{
            if (row[3]>0) System.out.printf("%s %d files, %d changed, %.3f -> %.3f MiB (-%.3f)%n",
                    ns,row[0],row[3],row[1]/1048576.,row[2]/1048576.,row[4]/1048576.);
        });
        assert all[0]>90000 && all[4]>0;
    }
}
