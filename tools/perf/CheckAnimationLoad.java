import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.google.gson.JsonObject;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipFile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.json.typeadapter.BakedAnimationsAdapter;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Matched GeckoLib 4.9.5 loads. Compare the actual hook against the original two-namespace policy. */
public final class CheckAnimationLoad {
    private static final List<BakedAnimations> PINNED = new ArrayList<>();
    private static final Set<String> MODS = Set.of("celestech", "superbwarfare", "neovitae", "ntgl", "oritech",
            "irons_spellbooks", "mowziesmobs", "cgs", "terramity");
    private static long positions, changed;
    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static ResourceManager manager(String pack, ZipFile zip) {
        var loader = CheckAnimationLoad.class.getClassLoader();
        var source = InstalledAssets.pack(pack);
        return (ResourceManager) Proxy.newProxyInstance(loader, new Class<?>[]{ResourceManager.class},
                (proxy, method, args) -> {
                    var id = (ResourceLocation) args[0];
                    var entry = zip.getEntry("assets/" + id.getNamespace() + "/" + id.getPath());
                    var resource = new Resource(source, () -> zip.getInputStream(entry));
                    return switch (method.getName()) {
                        case "getResource" -> Optional.of(resource);
                        case "getResourceOrThrow" -> resource;
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });
    }

    private static List<Keyframe<MathValue>> keys(BakedAnimations file) {
        var keys = new ArrayList<Keyframe<MathValue>>();
        for (var animation : file.animations().values()) {
            for (var bone : animation.boneAnimations()) {
                for (var stack : List.of(bone.rotationKeyFrames(), bone.positionKeyFrames(), bone.scaleKeyFrames())) {
                    keys.addAll(stack.xKeyframes());
                    keys.addAll(stack.yKeyframes());
                    keys.addAll(stack.zKeyframes());
                }
            }
        }
        return keys;
    }

    private static long sample(Keyframe<MathValue> frame, double fraction) {
        var point = new AnimationPoint(frame, fraction * frame.length(), frame.length(),
                frame.startValue().get(), frame.endValue().get());
        return Double.doubleToRawLongBits(frame.easingType().apply(point));
    }

    private static void compare(List<Keyframe<MathValue>> before, BakedAnimations file, boolean sharing) {
        var after = keys(file);
        if (before.size() != after.size()) throw new AssertionError("Lost keys");
        for (int i = 0; i < before.size(); i++) {
            var a = before.get(i);
            var b = after.get(i);
            if (a == b) continue;
            if (!sharing
                    || !(a.startValue() instanceof Constant) || !(a.endValue() instanceof Constant)
                    || a.startValue() != b.startValue() || a.endValue() != b.endValue()
                    || a.easingType() != b.easingType() || a.easingArgs().size() != b.easingArgs().size()
                    || Double.doubleToRawLongBits(a.length()) != Double.doubleToRawLongBits(b.length()))
                throw new AssertionError("Changed key " + i);
            for (int j = 0; j < a.easingArgs().size(); j++) {
                var arg = a.easingArgs().get(j);
                if (a.easingType() != EasingType.CATMULLROM || !(arg instanceof Constant) || arg != b.easingArgs().get(j))
                    throw new AssertionError("Changed control point " + i);
            }
            if (sample(a, 0.25) != sample(b, 0.25) || sample(a, 0.75) != sample(b, 0.75))
                throw new AssertionError("Changed interpolation " + i);
            changed++;
        }
    }

    private static final ThreadMXBean ALLOC = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static long baselineBytes, candidateBytes, streamed;

    private static long allocated() {
        return ALLOC.getThreadAllocatedBytes(Thread.currentThread().threadId());
    }

    private static void stream(Method read, ResourceManager builtin, ResourceManager custom, ResourceLocation id)
            throws Exception {
        var result = new CallbackInfoReturnable<JsonObject>("loadFile", true);
        read.invoke(null, id, custom, result);
        if (result.isCancelled()) throw new AssertionError("Overrode custom pack " + id);
        if (streamed == 0) {
            // Exclude first-use adapter registration from the allocation comparison.
            FileLoader.loadFile(id, builtin);
            read.invoke(null, id, builtin, new CallbackInfoReturnable<JsonObject>("loadFile", true));
        }
        long start = allocated();
        var original = FileLoader.loadFile(id, builtin);
        baselineBytes += allocated() - start;
        start = allocated();
        read.invoke(null, id, builtin, result);
        candidateBytes += allocated() - start;
        if (!result.isCancelled() || !original.toString().equals(result.getReturnValue().toString()))
            throw new AssertionError("Changed JSON " + id);
        streamed++;
    }

    public static void main(String[] args) throws Exception {
        boolean compareStreams = args[1].equals("stream");
        var read = Class.forName("com.cybersicilian.exile_core.mixin.compat.geckolib.StreamGeometryMixin")
                .getDeclaredMethod("exile$streamFile", ResourceLocation.class, ResourceManager.class, CallbackInfoReturnable.class);
        read.setAccessible(true);
        boolean candidate = args[1].equals("candidate");
        var hook = Class.forName("com.cybersicilian.exile_core.mixin.compat.geckolib.CompactAnimationMixin")
                .getDeclaredMethod("exile$shareAnimationKeys", BakedAnimations.class, ResourceManager.class, ResourceLocation.class);
        hook.setAccessible(true);
        var names = new TreeSet<String>();
        long start = used();
        // Match GeckoLibCache.loadAnimations, including release of the temporary Constant cache.
        BakedAnimationsAdapter.COMPRESSION_CACHE = new ConcurrentHashMap<>();
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip = new ZipFile(path.toFile())) {
                    String ns = InstalledAssets.namespace(zip);
                    if (!MODS.contains(ns) && !(compareStreams && (ns.equals("exile_core") || ns.equals("exile_frontier")))) continue;
                    var builtin = manager("mod/" + ns, zip);
                    var custom = manager("file/control", zip);
                    var entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        var name = entries.nextElement().getName();
                        if (!name.endsWith(".json")) continue;
                        String root = "assets/" + ns + "/";
                        if (!name.startsWith(root + "animations/") && !(compareStreams && name.startsWith(root + "geo/"))) continue;
                        var id = ResourceLocation.fromNamespaceAndPath(ns, name.substring(root.length()));
                        if (compareStreams) {
                            stream(read, builtin, custom, id);
                            continue;
                        }
                        var file = FileLoader.loadAnimationsFile(id, builtin);
                        var before = keys(file);
                        hook.invoke(null, file, custom, id);
                        compare(before, file, false);
                        if (candidate) {
                            System.setProperty("exilecraft.optimize.animationKeys", "false");
                            hook.invoke(null, file, builtin, id);
                            compare(before, file, false);
                            System.clearProperty("exilecraft.optimize.animationKeys");
                            System.setProperty("exilecraft.optimize.geometry", "false");
                            hook.invoke(null, file, builtin, id);
                            System.clearProperty("exilecraft.optimize.geometry");
                        }
                        compare(before, file, candidate);
                        PINNED.add(file);
                        names.add(ns);
                        positions += before.size();
                    }
                }
            }
        } finally {
            BakedAnimationsAdapter.COMPRESSION_CACHE = null;
        }
        if (compareStreams) {
            if (streamed != 839 || candidateBytes >= baselineBytes) throw new AssertionError("No allocation reduction");
            System.out.printf("files=%d allocated %.2f -> %.2f MiB%n", streamed, baselineBytes / 1048576., candidateBytes / 1048576.);
            return;
        }
        if (!names.equals(MODS) || PINNED.size() != 258 || positions != 344130 || changed != (candidate ? 340735 : 0))
            throw new AssertionError("Recheck .7 inputs and parser output " + names + " positions=" + positions + " changed=" + changed);
        System.out.printf("%s files=%d positions=%d replaced=%d retained=%.2f MiB%n",
                args[1], PINNED.size(), positions, changed, (used() - start) / 1048576.);
    }
}
