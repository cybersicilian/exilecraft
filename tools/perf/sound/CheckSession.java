package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.SoundBuffer;
import cpw.mods.niofs.union.UnionFileSystemProvider;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.openal.SOFTLoopback.*;

/** Real OpenAL Soft uploads in an isolated loopback context. No playback or sample rendering. */
public final class CheckSession {
    private static SessionSounds.Exit visit() {
        Object level=new Object();
        return () -> level;
    }
    private static final boolean MEASURE=Boolean.getBoolean("fixture.measure");
    private static boolean enabled;

    private record Upload(Channel channel, int id, int size, byte[] hash) {}

    private static Upload attach(SoundBuffer sound) throws Exception {
        var f=SoundBuffer.class.getDeclaredField("data");
        f.setAccessible(true);
        var data=(ByteBuffer)f.get(sound);
        var digest=MessageDigest.getInstance("SHA-256");
        if (data!=null) digest.update(data.duplicate());
        byte[] hash=data==null?null:digest.digest();
        var factory=Channel.class.getDeclaredMethod("create");
        factory.setAccessible(true);
        var channel=(Channel)factory.invoke(null);
        channel.attachStaticBuffer(sound);
        var src=Channel.class.getDeclaredField("source");
        src.setAccessible(true);
        int id=alGetSourcei(src.getInt(channel),AL_BUFFER);
        assert id!=0 && alIsBuffer(id) && f.get(sound)==null;
        int size=alGetBufferi(id,AL_SIZE);
        assert size>0 && (data==null || size==data.remaining()) && alGetError()==AL_NO_ERROR;
        return new Upload(channel,id,size,hash);
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation,CompletableFuture<SoundBuffer>> entries(SoundBufferLibrary library) throws Exception {
        var cache=SoundBufferLibrary.class.getDeclaredField("cache");
        cache.setAccessible(true);
        return (Map<ResourceLocation,CompletableFuture<SoundBuffer>>)cache.get(library);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.parse(path);
    }

    private static void snap(String stage) throws IOException, InterruptedException {
        if (!MEASURE) return;
        System.gc();
        Thread.sleep(200);
        var pool=java.lang.management.ManagementFactory.getPlatformMXBeans(java.lang.management.BufferPoolMXBean.class)
                .stream().filter(b -> b.getName().equals("direct")).findFirst().orElseThrow();
        System.out.println("SNAP "+stage+" "+pool.getTotalCapacity());
        System.out.flush();
        if (System.in.read()!='x') throw new IOException("sampler");
    }

    // A deliberately broad traversal through distinct sets of installed ambient effects.
    private static void visitCaves(SoundBufferLibrary library, SoundBuffer hot) throws Exception {
        try (var input=CheckSession.class.getResourceAsStream("/exile_core/sound-sizes.tsv")) {
            var hints=new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).lines().toList();
            List<Upload> previous=List.of();
            int total=0;
            for (String place:List.of("primordial_caves","abyssal_chasm","toxic_caves",
                    "forlorn_hollows","candy_cavity","magnetic_caves")) {
                var current=new ArrayList<Upload>();
                var reused=attach(hot);
                assert reused.hash==null;
                reused.channel.destroy();
                for (String row:hints) {
                    if (!row.startsWith("alexscaves:sounds/ambient/"+place+"/")) continue;
                    var sound=library.getCompleteBuffer(id(row.split("\t")[0])).join();
                    var upload=attach(sound);
                    upload.channel.destroy();
                    current.add(upload);
                    total+=upload.size;
                }
                assert !current.isEmpty();
                SessionSounds.afterStop(true,visit(),library);
                for (var upload:previous) assert alIsBuffer(upload.id)!=enabled;
                for (var upload:current) assert alIsBuffer(upload.id);
                assert alGetError()==AL_NO_ERROR;
                previous=current;
                snap(place);
            }
            System.out.println("CAVES "+total);
        }
    }

    private static void run(Map<String,FileSystem> jars) throws Exception {
        var heartbeat=new Sound(id("firstaid:heartbeat"),null,null,1,Sound.Type.FILE,false,true,16);
        var external=id("firstaid:sounds/use_bandage.ogg");
        ResourceProvider resources=key -> {
            String ns=key.getNamespace();
            var path=jars.get(ns).getPath("assets",ns,key.getPath());
            String pack=key.equals(external)?"file/override.zip":"mod/"+ns;
            return Optional.of(new Resource(InstalledAssets.pack(pack), () -> Files.newInputStream(path)));
        };
        var library=new SoundBufferLibrary(resources);
        var cache=entries(library);
        var sounds=List.of(id("immersiveengineering:sounds/fermenter.ogg"),
                id("immersiveengineering:sounds/mill_creaking.ogg"),
                id("species:sounds/item/wrecked_trinkets/totem_of_dying/loop.ogg"),
                id("aether:sounds/portal/travel.ogg"));
        library.preload(List.of(heartbeat)).join();
        var warm=library.getCompleteBuffer(heartbeat.getPath());
        var custom=library.getCompleteBuffer(external);
        var keep=attach(warm.join());
        var pack=attach(custom.join());
        keep.channel.destroy();
        pack.channel.destroy();
        var waiting=new CompletableFuture<SoundBuffer>();
        var unfinished=id("firstaid:sounds/take_pills.ogg");
        var bad=id("aether:sounds/entity/spirit/wake.ogg");
        var cancelled=id("aether:sounds/portal/trigger.ogg");
        var pendingUpload=id("firstaid:sounds/tinnitus.ogg");
        var unused=library.getCompleteBuffer(pendingUpload);
        unused.join();
        cache.put(unfinished,waiting);
        cache.put(bad,CompletableFuture.failedFuture(new IOException("fixture")));
        cache.put(cancelled,new CompletableFuture<>());
        cache.get(cancelled).cancel(false);
        var frequent=library.getCompleteBuffer(id("firstaid:sounds/defibrillator_use.ogg")).join();
        var hot=attach(frequent);
        hot.channel.destroy();
        int controls=cache.size();
        var originals=new LinkedHashMap<ResourceLocation,Upload>();
        snap("start");
        int total=0;
        for (var key:sounds) {
            var sound=library.getCompleteBuffer(key);
            var upload=attach(sound.join());
            assert library.getCompleteBuffer(key)==sound;
            originals.put(key,upload);
            total+=upload.size;
        }
        SessionSounds.afterStop(false,visit(),library);
        SessionSounds.afterStop(true,() -> null,library);
        assert cache.size()==controls+sounds.size();
        for (var upload:originals.values()) {
            assert alIsBuffer(upload.id);
            upload.channel.destroy();
            assert alIsBuffer(upload.id);
        }
        var firstVisit=visit();
        SessionSounds.afterStop(true,firstVisit,library);
        SessionSounds.afterStop(true,firstVisit,library);
        for (var e:originals.entrySet()) {
            var future=cache.get(e.getKey());
            assert future!=null && future.isDone() && alIsBuffer(e.getValue().id);
        }
        // Replay a frequent effect in the second visit without reuploading it.
        var again=attach(frequent);
        assert again.id==hot.id && again.hash==null;
        again.channel.destroy();
        snap("loaded");
        long start=System.nanoTime();
        var secondVisit=visit();
        SessionSounds.afterStop(true,secondVisit,library);
        long cleanup=System.nanoTime()-start;
        SessionSounds.afterStop(true,secondVisit,library);
        assert alIsBuffer(again.id);
        assert cache.size()==controls+(enabled?0:sounds.size());
        assert cache.get(heartbeat.getPath())==warm && alIsBuffer(keep.id);
        assert cache.get(external)==custom && alIsBuffer(pack.id);
        assert cache.get(pendingUpload)==unused && cache.get(unfinished)==waiting && !waiting.isDone();
        assert cache.get(bad).isCompletedExceptionally() && cache.get(cancelled).isCancelled();
        for (var upload:originals.values()) assert alIsBuffer(upload.id)!=enabled;
        assert alGetError()==AL_NO_ERROR;
        snap("exited");
        if (MEASURE) visitCaves(library,frequent);
        long longest=0;
        var joined=new ArrayList<Upload>();
        for (var e:originals.entrySet()) {
            start=System.nanoTime();
            var sound=library.getCompleteBuffer(e.getKey()).join();
            longest=Math.max(longest,System.nanoTime()-start);
            var restored=attach(sound);
            joined.add(restored);
            if (enabled) assert Arrays.equals(restored.hash,e.getValue().hash);
            else assert restored.hash==null && restored.id==e.getValue().id;
            assert restored.size==e.getValue().size;
            restored.channel.destroy();
        }
        snap("rejoined");
        library.clear();
        assert cache.isEmpty() && !alIsBuffer(keep.id) && !alIsBuffer(pack.id);
        for (var upload:joined) assert !alIsBuffer(upload.id);
        assert alGetError()==AL_NO_ERROR;
        snap("released");
        if (!MEASURE) {
            // No preload this cycle. An independent source still holds a reference
            // on the first attempt. OpenAL rejects deletion and the cache must survive.
            var retry=library.getCompleteBuffer(heartbeat.getPath());
            var attached=attach(retry.join());
            SessionSounds.afterStop(true,visit(),library);
            if (enabled) System.out.println("Expect one OpenAL invalid-operation diagnostic for the held source");
            SessionSounds.afterStop(true,visit(),library);
            assert cache.get(heartbeat.getPath())==retry && alIsBuffer(attached.id);
            assert alGetError()==AL_NO_ERROR;
            attached.channel.destroy();
            SessionSounds.afterStop(true,visit(),library);
            assert cache.isEmpty()==enabled && alIsBuffer(attached.id)!=enabled;
            library.clear();
            assert !alIsBuffer(attached.id) && alGetError()==AL_NO_ERROR;
        }
        System.out.println("PASS session enabled="+enabled+" compact="+Boolean.getBoolean("exilecraft.compact")
                +" bytes="+total+" cleanup="+cleanup+" longest="+longest);
    }

    public static void main(String[] args) throws Exception {
        enabled=args[1].equals("auto");
        var mods=Path.of(args[0],"mods");
        var provider=new UnionFileSystemProvider();
        assert alcIsExtensionPresent(0,"ALC_SOFT_loopback");
        long device=alcLoopbackOpenDeviceSOFT((CharSequence)null);
        assert device!=0;
        long ctx=alcCreateContext(device,new int[]{ALC_FREQUENCY,44100,ALC_FORMAT_CHANNELS_SOFT,
                ALC_STEREO_SOFT,ALC_FORMAT_TYPE_SOFT,ALC_SHORT_SOFT,0});
        assert ctx!=0 && alcMakeContextCurrent(ctx);
        try (var first=provider.newFileSystem(null,new Path[]{mods.resolve("firstaid-1.3.6+neoforge1.21.1.jar")});
             var aether=provider.newFileSystem(null,new Path[]{mods.resolve("aether-1.21.1-1.5.10-neoforge.jar")});
             var species=provider.newFileSystem(null,new Path[]{mods.resolve("species-4.1_1.21.1.jar")});
             var caves=provider.newFileSystem(null,new Path[]{mods.resolve("alexscaves-1.1.3-neoforge+1.21.1.jar")});
             var machines=provider.newFileSystem(null,new Path[]{mods.resolve("ImmersiveEngineering-1.21.1-12.4.2-194.jar")})) {
            AL.createCapabilities(ALC.createCapabilities(device));
            run(Map.of("firstaid",first,"aether",aether,"species",species,"immersiveengineering",machines,"alexscaves",caves));
        } finally {
            alcMakeContextCurrent(0);
            alcDestroyContext(ctx);
            alcCloseDevice(device);
        }
    }
}
