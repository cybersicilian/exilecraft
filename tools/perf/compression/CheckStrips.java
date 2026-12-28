package com.cybersicilian.exile_core.client.perf;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;

public class CheckStrips {
    static boolean gl;
    private static void checkFrame(NativeImage[] reference, NativeImage[] actual, int index,int row) {
        assert actual.length==reference.length;
        for (int m=0;m<actual.length;m++) {
            int side=64>>m;
            for(int y=0;y<side;y++) for(int x=0;x<side;x++)
                assert actual[m].getPixelRGBA(x,row*side+y)==reference[m].getPixelRGBA(x,index*side+y)
                        : m+" "+index+" "+row+" "+x+" "+y;
        }
    }

    static void strip(PerfProfiles profiles, ZipFile zip, String path) throws Exception {
        var source=SpriteResourceLoader.create(List.of(AnimationMetadataSection.SERIALIZER));
        var loader=CompactSprites.wrap(source,profiles,true);
        var id=ResourceLocation.fromNamespaceAndPath("the_sift","block/"+path);
        String root="assets/the_sift/textures/block/"+path+".png";
        var asset=new Resource(InstalledAssets.pack("mod/the_sift"),()->zip.getInputStream(zip.getEntry(root)),
                ()->ResourceMetadata.fromJsonStream(zip.getInputStream(zip.getEntry(root+".mcmeta"))));
        var other=new Resource(InstalledAssets.pack("file/custom"),asset::open,asset::metadata);
        try (var override=loader.loadSprite(id,other)) {
            assert !(override instanceof CompactSprites.AuditedStrip);
        }
        for(int depth:new int[]{2,4}) try (var sprite=(CompactSprites.AuditedStrip)loader.loadSprite(id,asset);
                                          var control=loader.loadSprite(id,asset)) {
            sprite.increaseMipLevel(depth);
            control.increaseMipLevel(depth);
            var original=sprite.getOriginalImage();
            assert !sprite.ready() && StripTicker.tryCreate(sprite)==null;
            var frames=StripFrames.pack(sprite.byMipLevel);
            assert frames!=null : path+" depth "+depth+" exceeded budget";
            assert frames.residentBytes()<frames.rawBytes();
            if (gl) {
                CheckCompressionGL.compare(sprite,control,depth);
                continue;
            }
            // Model the completed synchronous upload. No GL or Minecraft client here.
            var ready=CompactSprites.AuditedStrip.class.getDeclaredField("uploaded");
            ready.setAccessible(true);
            ready.setBoolean(sprite,true);
            try(var ticker=StripTicker.prepare(sprite)) {
                assert ticker!=null && sprite.byMipLevel.length==1;
                for(int step=0;step<=1024;step++) {
                    if (step%8==0) {
                        int frame=(step/8)%64;
                        checkFrame(control.byMipLevel,ticker.activePair(),frame,frame&1);
                        checkFrame(control.byMipLevel,ticker.activePair(),(frame+1)%64,1-(frame&1));
                    }
                    ticker.advance();
                }
                assert sprite.getOriginalImage()==original;
                try(var fallback=sprite.createTicker()) {
                    assert fallback!=null;
                    for(int i=0;i<64;i++) checkFrame(control.byMipLevel,sprite.byMipLevel,i,i);
                }
            }
            System.out.println("PASS "+path+" mips="+depth+" upper bytes="+frames.rawBytes()+" packed+buffers="+frames.residentBytes());
        }
    }

    static void gpu(ZipFile zip) throws Exception {
        int count=0;
        var entries=zip.entries();
        while(entries.hasMoreElements()) {
            var e=entries.nextElement();
            String prefix="assets/exile_frontier/";
            if (!e.getName().startsWith(prefix+"textures/entity/") || !e.getName().endsWith(".png")) continue;
            var id=ResourceLocation.fromNamespaceAndPath("exile_frontier",e.getName().substring(prefix.length()));
            if (!StandaloneBc7.candidate(id,1024,1024)) continue;
            try(var pixels=NativeImage.read(zip.getInputStream(e))) {
                assert StandaloneBc7.candidate(id,pixels.getWidth(),pixels.getHeight());
                assert !StandaloneBc7.candidate(id,512,512);
                assert StandaloneBc7.acceptable(pixels,pixels);
                if (gl) CheckCompressionGL.checkCard(id,pixels);
                count++;
            }
        }
        assert count==6;
        for(int bits=0;bits<16;bits++)
            assert StandaloneBc7.supported((bits&1)>0,(bits&2)>0,(bits&4)>0,(bits&8)>0)
                    == ((bits&3)>0 && (bits&12)==8);
        try(var src=new NativeImage(8,8,true); var dst=new NativeImage(8,8,true)) {
            dst.setPixelRGBA(0,0,0x01000000);
            assert !StandaloneBc7.acceptable(src,dst);
            dst.setPixelRGBA(0,0,33);
            assert !StandaloneBc7.acceptable(src,dst);
            dst.fillRect(0,0,8,8,0x040404);
            assert !StandaloneBc7.acceptable(src,dst);
            dst.fillRect(0,0,8,8,0x030303);
            assert StandaloneBc7.acceptable(src,dst);
        }
        System.out.println("PASS six original base coats, format, shader, source and readback gates");
    }

    public static void main(String[] args) throws Exception {
        var profiles=PerfProfiles.parse(JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject());
        try(var zip=new ZipFile(args[1])) {
            strip(profiles,zip,"ichor_still");
            strip(profiles,zip,"ichor_flow");
        }
        try(var zip=new ZipFile(args[2])) { gpu(zip); }
    }
}
