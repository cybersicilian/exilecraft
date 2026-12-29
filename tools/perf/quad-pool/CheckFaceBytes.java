import ca.fxco.moreculling.api.quad.QuadOpacity;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.util.*;
import net.caffeinemc.mods.sodium.client.model.quad.BakedQuadView;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFlags;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class CheckFaceBytes {
    private static final String FLAG = "exilecraft.experiment.faceBytes";
    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.neoforge.FaceBytesMixin";

    static void pins(boolean standard) {
        var plugin = new CompatMixinPlugin();
        var mods = LoadingModList.installed;
        System.clearProperty(FLAG);
        assert !plugin.shouldApplyMixin("target", MIXIN);
        System.setProperty(FLAG, "true");
        System.setProperty("exilecraft.compact", "false");
        assert !plugin.shouldApplyMixin("target", MIXIN);
        System.setProperty("exilecraft.compact", Boolean.toString(!standard));
        System.setProperty("exilecraft.experiment.shared", Boolean.toString(standard));
        assert plugin.shouldApplyMixin("target", MIXIN);
        for (String id : List.of("sodium", "neoforge", "ferritecore", "moreculling")) {
            var original = mods.remove(id);
            assert !plugin.shouldApplyMixin("target", MIXIN);
            mods.put(id, new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, "changed"))));
            assert !plugin.shouldApplyMixin("target", MIXIN);
            mods.put(id, original);
        }
    }

    static void guards(byte[] bytes) throws Exception {
        var transform = CompatMixinPlugin.class.getDeclaredMethod("compactFace", ClassNode.class);
        transform.setAccessible(true);
        for (int variant = 0; variant <= 6; variant++) {
            var node = new ClassNode();
            new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
            var flags = node.fields.stream().filter(f -> f.name.equals("flags")).findFirst().orElseThrow();
            var read = node.methods.stream().filter(m -> m.name.equals("moreculling$getTextureTranslucency")).findFirst().orElseThrow();
            var reset = node.methods.stream().filter(m -> m.name.equals("moreculling$resetTranslucencyCache")).findFirst().orElseThrow();
            switch (variant) {
                case 1 -> node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, "added", "Z", null, null));
                case 2 -> flags.access = Opcodes.ACC_PUBLIC;
                case 3 -> reset.instructions.insert(new InsnNode(Opcodes.NOP));
                case 4 -> read.instructions.insert(new InsnNode(Opcodes.NOP));
                case 5 -> node.methods.forEach(m -> {
                    for (var op : m.instructions)
                        if (op instanceof MethodInsnNode call && call.name.equals("getQuadFlags")) call.name = "changed";
                });
                case 6 -> node.methods.getFirst().instructions.insert(
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, "flags", "I"));
            }
            var saved = read.instructions.toArray();
            transform.invoke(null, node);
            assert flags.desc.equals(variant == 0 ? "B" : "I") : variant;
            if (variant != 0) assert Arrays.equals(saved, read.instructions.toArray());
        }
        System.out.println("PASS byte layout and six bypasses");
    }

    private static void opacity() {
        var sprite = new TextureAtlasSprite(1);
        var face = new BakedQuad(new int[32], -1, Direction.EAST, sprite, true);
        var cache = (QuadOpacity) face;
        int flags = ((BakedQuadView) face).getFlags();
        for (int i = 0; i < 64; i++) {
            boolean expected = sprite.translucent = (i & 1) != 0;
            assert cache.moreculling$getTextureTranslucency() == expected;
            sprite.translucent = !expected;
            assert cache.moreculling$getTextureTranslucency() == expected;
            assert sprite.probes == i + 1;
            cache.moreculling$resetTranslucencyCache();
            assert flags == ((BakedQuadView) face).getFlags();
        }
    }

    static void check(BakedQuad[][] models) {
        opacity();
        long digest = 0;
        int count = 0, mask = 0;
        var sample = new BakedQuad[65536];
        for (var model : models) for (var face : model) {
            var view = (BakedQuadView) face;
            int flags = view.getFlags();
            assert flags == ModelQuadFlags.getQuadFlags(view, face.getDirection()) && (flags & ~7) == 0;
            mask |= 1 << flags;
            digest = 31 * digest + flags;
            if (count < sample.length) sample[count] = face;
            count++;
        }
        assert count == 471450 && mask == 0xce && digest == 0x9a060b02275c66cL;
        for (var q : sample) {
            QuadOpacity cache = (QuadOpacity) q;
            assert cache.moreculling$getTextureTranslucency() == q.getSprite().translucent;
        }
        System.out.printf("FLAGS %d mask=%x digest=%x%n", count, mask, digest);
    }
}
