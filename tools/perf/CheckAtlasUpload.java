import com.mojang.blaze3d.platform.NativeImage;
import java.lang.invoke.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;
import static org.lwjgl.opengl.GL11C.*;

/** Weave the pinned client, isolate the actual handler and simulate NativeImage uploads without a GL context. */
public final class CheckAtlasUpload {
    public static int width, height;
    private static int level, w, h, cursor, resets, uploads, override, queries;
    private static boolean mip, render, fail;
    private static String vendor, driver;
    private static final RuntimeException STOP = new RuntimeException("simulated upload failure");

    public static int getWidth(NativeImage image) { return w + (override == 1 ? 1 : 0); }
    public static int getHeight(NativeImage image) { return h + (override == 2 ? 1 : 0); }
    public static NativeImage.Format format(NativeImage image) { return override == 3 ? null : NativeImage.Format.RGBA; }
    public static boolean isOnRenderThread() { return render; }
    public static String glGetString(int key) {
        assert render && (key == GL_VENDOR || key == GL_VERSION);
        queries++;
        return key == GL_VENDOR ? vendor : driver;
    }
    public static void _pixelStore(int key, int value) {
        assert key == GL_UNPACK_SKIP_ROWS && value == 0;
        resets++;
    }
    public static void upload(NativeImage image, int m, int x, int y, int sx, int sy,
            int cols, int rows, boolean mipmap, boolean close) {
        assert m == level && x == 131 && y == 731 + cursor && sx == 0 && sy == cursor;
        assert cols == w && rows > 0 && cols * rows <= 524288 && cursor + rows <= h;
        assert mip == mipmap && !close;
        cursor += rows;
        if (++uploads == 2 && fail) throw STOP;
    }

    static MethodHandle weave() throws Throwable {
        String name = "net.minecraft.client.renderer.texture.SpriteContents";
        var transformer = OfflineMixin.start("upload.json");
        var host = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            new ClassReader(transformer.transformClassBytes(name, name, in.readAllBytes())).accept(host, 0);
        }
        var upload = host.methods.stream().filter(m -> m.name.equals("upload")).findFirst().orElseThrow();
        var probe = host.methods.stream().filter(m -> m.name.contains("exile$atlasRows")).findFirst().orElseThrow();
        int guards = 0, original = 0;
        for (var insn : upload.instructions) if (insn instanceof MethodInsnNode call) {
            if (call.name.equals(probe.name)) guards++;
            if (call.name.equals("upload") && call.desc.equals("(IIIIIIIZZ)V")) {
                assert guards == 1;
                original++;
            }
        }
        assert guards == 1 && original == 1;
        probe.desc = "(Ljava/lang/Object;" + probe.desc.substring(1);
        probe.access = ACC_PUBLIC | ACC_STATIC;
        for (var node : probe.instructions.toArray()) {
            if (node instanceof FieldInsnNode f && f.owner.equals(host.name)) {
                assert f.getOpcode() == GETFIELD;
                probe.instructions.insertBefore(f, new InsnNode(POP));
                f.setOpcode(GETSTATIC);
                f.owner = "CheckAtlasUpload";
            }
            if (!(node instanceof MethodInsnNode c)) continue;
            if (c.owner.equals("com/mojang/blaze3d/platform/NativeImage")) {
                c.desc = "(L" + c.owner + ";" + c.desc.substring(1);
                c.setOpcode(INVOKESTATIC);
                c.owner = "CheckAtlasUpload";
            } else if (c.owner.equals("org/lwjgl/opengl/GL11C") || c.owner.equals("com/mojang/blaze3d/systems/RenderSystem")
                    || c.owner.equals("com/mojang/blaze3d/platform/GlStateManager")) c.owner = "CheckAtlasUpload";
        }
        var out = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        out.visit(V21, ACC_PUBLIC, "Isolated", null, "java/lang/Object", null);
        probe.accept(out);
        out.visitEnd();
        var lookup = MethodHandles.lookup().defineHiddenClass(out.toByteArray(), true);
        return lookup.findStatic(lookup.lookupClass(), probe.name,
                MethodType.fromMethodDescriptorString(probe.desc, CheckAtlasUpload.class.getClassLoader()));
    }

    public static void main(String[] args) throws Throwable {
        if (!CheckAtlasUpload.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        var hook = weave();
        String key = "exilecraft.optimize.atlasUpload";
        int cases = 0, split = 0, failures = 0;
        for (boolean compact : List.of(true, false)) for (String mode : List.of("auto", "true", "false"))
        for (int size : new int[]{16, 256, 1792, 2048, 2560, 4096, 16384, 32768})
        for (int variant = 0; variant <= 13; variant++) for (level = 0; level <= 4; level++) {
            System.setProperty("exilecraft.compact", Boolean.toString(compact));
            if (mode.equals("auto")) System.clearProperty(key); else System.setProperty(key, mode);
            width = size;
            height = variant == 13 ? 1024 : size;
            w = width >> level;
            h = height >> level;
            mip = level != 0 || compact;
            override = variant;
            render = variant != 4;
            vendor = variant == 5 ? "NVIDIA" : variant == 6 ? null : "Apple";
            driver = variant == 7 ? "4.1" : variant == 8 ? null : "4.1 Metal - 91.7";
            fail = variant == 12;
            cursor = resets = uploads = queries = 0;
            boolean candidate = (variant == 0 || variant >= 12) && mode.equals("true") && w <= 16384
                    && (long) w * h > 524288 && (long) width * height >= 4194304;
            try {
                boolean passthrough = (boolean) hook.invoke(null, null, level, 131, 731,
                        variant == 9 ? 1 : 0, variant == 10 ? 1 : 0, w, h, mip, variant == 11);
                assert passthrough != candidate;
                assert candidate ? cursor == h && uploads >= 2 && resets == 1 : uploads == 0 && resets == 0;
                if (candidate) split++;
            } catch (RuntimeException error) {
                if (error != STOP) throw error;
                assert fail && candidate && resets == 1 && uploads == 2;
                failures++;
            }
            if (!mode.equals("true") || !render || size < 2048) assert queries == 0;
            cases++;
        }
        assert split > 0 && failures > 0;
        System.out.println("PASS " + cases + " uploads, " + split + " splits and " + failures + " exceptional resets");
    }
}
