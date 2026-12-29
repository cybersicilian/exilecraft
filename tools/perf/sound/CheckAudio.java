package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.audio.SoundBuffer;
import it.unimi.dsi.fastutil.floats.FloatConsumer;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import org.lwjgl.BufferUtils;

public final class CheckAudio {
    private static final LongAdder bytes = new LongAdder(), calls = new LongAdder();
    private static boolean optimized;
    private static final boolean MEASURE=Boolean.getBoolean("fixture.measure");
    private static final List<SoundBuffer> retained=new ArrayList<>();

    private static void sample(String stage) throws Exception {
        var direct=java.lang.management.ManagementFactory.getPlatformMXBeans(java.lang.management.BufferPoolMXBean.class)
                .stream().filter(pool -> pool.getName().equals("direct")).findFirst().orElseThrow();
        if (!stage.equals("decoded")) {
            System.gc();
            Thread.sleep(250);
        }
        System.out.println("SNAP "+stage+" "+direct.getTotalCapacity());
        System.out.flush();
        if (System.in.read()!='x') throw new IOException("lost sampler");
    }

    public static ByteBuffer createByteBuffer(int size) {
        bytes.add(size);
        calls.increment();
        return BufferUtils.createByteBuffer(size);
    }

    private static void synthetic() throws Exception {
        for (int count : new int[]{0, 1, 8192, 8193, 256001, 262144, 262145, 524289}) {
            class Signal implements FloatSampleSource {
                int remaining=count;
                boolean first=true;
                public boolean readChunk(FloatConsumer out) {
                    if (first) { first=false; return true; }
                    if (remaining==0) return false;
                    for (int i=Math.min(remaining,617); i>0; i--)
                        out.accept((remaining--%1889-944)/512f);
                    return true;
                }
                public AudioFormat getFormat() { return new AudioFormat(44100,16,1,true,false); }
                public void close() {}
            }
            ByteBuffer expected=new Signal().readAll();
            ByteBuffer result=SizedAudio.collect(new Signal(),524288);
            assert result.isDirect() && result.order()==expected.order() && result.equals(expected);
        }
    }

    private static Object field(SoundBuffer sound, String name) throws Exception {
        var f=SoundBuffer.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(sound);
    }

    private static String signature(SoundBuffer sound) throws Exception {
        var data=(ByteBuffer)field(sound,"data");
        assert data.position()==0 && data.isDirect();
        var digest=MessageDigest.getInstance("SHA-256");
        digest.update(data.duplicate());
        return field(sound,"format")+" "+data.order()+" "+data.remaining()+" "+HexFormat.of().formatHex(digest.digest());
    }

    private static void decode(Path mods, String jar, String name, int expected, List<String> checks) throws Exception {
        var id=ResourceLocation.parse(name);
        var bundled=InstalledAssets.pack("mod/"+id.getNamespace());
        var external=InstalledAssets.pack("file/override.zip");
        try (var fs=new cpw.mods.niofs.union.UnionFileSystemProvider().newFileSystem(null, new Path[]{mods.resolve(jar)})) {
            var path=fs.getPath("assets",id.getNamespace(),id.getPath());
            ResourceProvider resources=key -> key.equals(id)
                    ? Optional.of(new Resource(bundled, () -> Files.newInputStream(path))) : Optional.empty();
            ResourceProvider custom=key -> Optional.of(new Resource(external, () -> Files.newInputStream(path)));
            if (!MEASURE) try (var input=resources.open(id)) {
                assert SizedAudio.capacity(id,input,resources)==expected : name+" "+input.available();
                assert SizedAudio.capacity(id,input,custom)==0;
                assert SizedAudio.capacity(id,input,key -> Optional.empty())==0;
                assert SizedAudio.capacity(id.withSuffix(".old"),input,resources)==0;
                input.read();
                assert SizedAudio.capacity(id,input,resources)==0;
            }
            if (!MEASURE) assert SizedAudio.capacity(id,new InputStream() {
                public int read() { return -1; }
                public int available() throws IOException { throw new IOException("unknown length"); }
            },resources)==0;
            bytes.reset();
            calls.reset();
            var cache=new SoundBufferLibrary(resources);
            long start=System.nanoTime();
            var pending=cache.getCompleteBuffer(id);
            var sound=pending.join();
            long elapsed=System.nanoTime()-start;
            assert cache.getCompleteBuffer(id)==pending;
            var data=(ByteBuffer)field(sound,"data");
            int actual=data.remaining();
            // JOrbis can return fewer PCM frames than the final granule. Compare
            // the complete result to the stock decoder, including the exact limit.
            assert actual<=expected && actual>expected-8192 : id+" "+actual+" hint "+expected;
            long chunks=(actual+16383)/16384;
            assert calls.sum()==(optimized?1:chunks+1) : calls.sum();
            assert bytes.sum()==(optimized?expected:chunks*16384+actual);
            String sum=signature(sound);
            checks.add(name+" "+sum);
            System.out.println("TRACE "+name+" "+actual+" "+calls.sum()+" "+bytes.sum()+" "+elapsed);
            cache.clear();
            if (MEASURE) retained.add(sound);
            else if (name.startsWith("firstaid:")) {
                calls.reset();
                var replacement=new SoundBufferLibrary(custom);
                assert signature(replacement.getCompleteBuffer(id).join()).equals(sum);
                assert calls.sum()==chunks+1;
                replacement.clear();
                try (var stream=cache.getStream(id,false).join()) {
                    assert stream.getClass()==JOrbisAudioStream.class;
                }
                ResourceProvider broken=key -> Optional.of(new Resource(bundled, () -> new ByteArrayInputStream(new byte[185822])));
                try {
                    new SoundBufferLibrary(broken).getCompleteBuffer(id).join();
                    throw new AssertionError("corrupt Ogg accepted");
                } catch (java.util.concurrent.CompletionException failure) {
                    assert failure.getCause() instanceof IllegalStateException : failure;
                    checks.add("corrupt "+failure.getCause());
                }
            }
        }
    }

    private static void concurrent(Path mods) throws Exception {
        // Queue two distinct sounds through the real asynchronous cache.
        var jar=mods.resolve("firstaid-1.3.6+neoforge1.21.1.jar");
        try (var fs=new cpw.mods.niofs.union.UnionFileSystemProvider().newFileSystem(null,new Path[]{jar})) {
            var pack=InstalledAssets.pack("mod/firstaid");
            var cache=new SoundBufferLibrary(id -> Optional.of(new Resource(pack,
                    () -> Files.newInputStream(fs.getPath("assets","firstaid",id.getPath())))));
            var first=ResourceLocation.parse("firstaid:sounds/heartbeat.ogg");
            var second=ResourceLocation.parse("firstaid:sounds/tinnitus.ogg");
            var a=cache.getCompleteBuffer(first);
            var b=cache.getCompleteBuffer(second);
            assert a==cache.getCompleteBuffer(first) && a.join()!=b.join();
            String x=signature(a.join()), y=signature(b.join());
            assert !x.equals(y);
            cache.clear();
            var again=cache.getCompleteBuffer(second);
            assert again!=b && signature(again.join()).equals(y);
            assert signature(cache.getCompleteBuffer(first).join()).equals(x);
            cache.clear();
        }
    }

    public static void main(String[] args) throws Exception {
        optimized=args[1].equals("auto");
        var mods=Path.of(args[0],"mods");
        var checks=new ArrayList<String>();
        if (!MEASURE) synthetic();
        var machines="ImmersiveEngineering-1.21.1-12.4.2-194.jar";
        if (MEASURE) {
            decode(mods,machines,"immersiveengineering:sounds/buzzer.ogg",767936,checks);
            retained.clear();
            sample("start");
        }
        decode(mods,"firstaid-1.3.6+neoforge1.21.1.jar","firstaid:sounds/heartbeat.ogg",2654208,checks);
        decode(mods,"species-4.1_1.21.1.jar","species:sounds/item/wrecked_trinkets/totem_of_dying/loop.ogg",6081036,checks);
        decode(mods,"aether-1.21.1-1.5.10-neoforge.jar","aether:sounds/portal/travel.ogg",1729852,checks);
        decode(mods,machines,"immersiveengineering:sounds/mill_creaking.ogg",6613376,checks);
        decode(mods,machines,"immersiveengineering:sounds/fermenter.ogg",18125952,checks);
        if (MEASURE) {
            sample("decoded");
            sample("cached");
            retained.clear();
            sample("released");
        } else {
            concurrent(mods);
            Files.write(Path.of(args[1]+".checks"),checks);
        }
        System.out.println("PASS sound sizes "+args[1]+" compact="+Boolean.getBoolean("exilecraft.compact"));
    }
}
