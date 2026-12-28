import com.cybersicilian.exile_core.client.perf.LongSounds;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import java.util.*;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Check injected paths against pinned bytecode. Do not start a client or open an audio device. */
public final class CheckPressure {
    public static void main(String[] args) throws Exception {
        var transform = OfflineMixin.start("pressure.json");
        for (String owner : List.of("net.minecraft.client.sounds.SoundEngine",
                "net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion$DeviceResources")) {
            try (var stream = ClassLoader.getSystemResourceAsStream(owner.replace('.','/')+".class")) {
                var node = new ClassNode();
                new ClassReader(transform.transformClassBytes(owner, owner, stream.readAllBytes())).accept(node, 0);
                List<String> hits = new ArrayList<>();
                boolean sound = owner.endsWith("SoundEngine");
                for (var method : node.methods) {
                    if (!method.name.equals(sound ? "play" : "<init>")) continue;
                    for (var insn : method.instructions) if (insn instanceof MethodInsnNode call) {
                        if (call.name.contains("exile$")) hits.add("hook");
                        if (call.name.equals("shouldStream") || call.name.equals("getCompleteBuffer") ||
                                call.name.equals("getStream") || call.name.equals("createHandle")) hits.add(call.name);
                        if (call.owner.endsWith("/GlBufferArena") && call.name.equals("<init>")) hits.add("allocate");
                    }
                }
                var expected = sound ? List.of("shouldStream","hook","shouldStream","createHandle",
                        "getCompleteBuffer","getStream") : List.of("hook","allocate","hook","allocate");
                assert hits.equals(expected) : hits;
                System.out.println(owner+" "+hits);
            }
        }
        var id = ResourceLocation.parse("legendary_monsters:cloud_golem_music_stereo");
        assert LongSounds.candidate(id);
        assert !LongSounds.candidate(id.withSuffix("_alt"));
        assert !LongSounds.candidate(ResourceLocation.parse("other:cloud_golem_music_stereo"));
        assert !LongSounds.candidate(ResourceLocation.parse("immersiveengineering:fermenter"));
        var sound = new Sound(id,null,null,1,Sound.Type.FILE,false,false,16);
        var stock = new Resource(InstalledAssets.pack("mod/legendary_monsters"), () -> null);
        var external = new Resource(InstalledAssets.pack("file/example.zip"), () -> null);
        for (int mask=0;mask<4;mask++) {
            int flags=mask;
            assert LongSounds.bundled(sound, key -> Optional.of(
                    (flags & (sound.getPath().equals(key) ? 1 : 2)) == 0 ? stock : external)) == (mask==0);
        }
        assert !LongSounds.bundled(sound, key -> Optional.empty());
        System.out.println("Sound routing and override checks passed");
    }
}
