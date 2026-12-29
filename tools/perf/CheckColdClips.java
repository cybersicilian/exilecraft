import com.cybersicilian.exile_core.client.optional.ColdClips;
import com.cybersicilian.exile_core.client.optional.PackedKeyframes;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Exercise the actual hook, including cold map views, concurrent first reads and pack overrides. */
public final class CheckColdClips {
    private static BakedAnimations sample(int n, EasingType ease) {
        var result = new Object2ObjectOpenHashMap<String, Animation>();
        var a = new Constant(-0.0);
        var b = new Constant(10);
        for (var name : List.of("one", "two")) {
            var axis = new ObjectArrayList<Keyframe<MathValue>>();
            for (int i = 0; i < n; i++)
                axis.add(new Keyframe<>(i % 2 == 0 ? -0d : +0d, a, b, ease, List.of()));
            var rotation = new KeyframeStack<>(axis, new ObjectArrayList<>(), new ObjectArrayList<>());
            var bone = new BoneAnimation("arm", rotation, new KeyframeStack<>(), new KeyframeStack<>());
            result.put(name, new Animation(name, 20, Animation.LoopType.LOOP, new BoneAnimation[]{bone}, null));
        }
        return new BakedAnimations(result);
    }

    private static BakedAnimations apply(BakedAnimations input, String namespace, String pack) throws Exception {
        var id = ResourceLocation.fromNamespaceAndPath(namespace, "animations/example.animation.json");
        var resource = new Resource(InstalledAssets.pack(pack), () -> { throw new AssertionError("disk read"); });
        var manager = (ResourceManager) Proxy.newProxyInstance(CheckColdClips.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> Optional.of(resource));
        var hook = Class.forName("com.cybersicilian.exile_core.mixin.compat.geckolib.CompactAnimationMixin")
                .getDeclaredMethod("exile$shareAnimationKeys", BakedAnimations.class, ResourceManager.class,
                        ResourceLocation.class);
        hook.setAccessible(true);
        return (BakedAnimations) hook.invoke(null, input, manager, id);
    }

    private static void linearRows() throws Exception {
        var row = PackedKeyframes.class.getDeclaredField("state");
        row.setAccessible(true);
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int n : new int[]{4, 5, 24, 512, 513}) {
                var file = sample(n, EasingType.LINEAR);
                var a = file.getAnimation("one").boneAnimations()[0].rotationKeyFrames().xKeyframes();
                var b = file.getAnimation("two").boneAnimations()[0].rotationKeyFrames().xKeyframes();
                for (var axis : List.of(a, b)) {
                    MathValue value = new Constant(1);
                    for (int i = 0; i < n; i++) {
                        if (i == 6) value = new Constant(123); // Discontinuity.
                        var end = new Constant(i);
                        double length = i == 0 ? (axis == a ? -0d : +0d) : i * 0.1;
                        axis.set(i, new Keyframe<>(length, value, end, EasingType.LINEAR, List.of()));
                        value = end;
                    }
                }
                if (n > 10) b.set(9, a.get(9)); // Shared key, followed by a distinct start reference.
                var expectedA = List.copyOf(a);
                var expectedB = List.copyOf(b);
                apply(file, "exile_core", "mod/exile_core");
                var x = (PackedKeyframes) file.getAnimation("one").boneAnimations()[0].rotationKeyFrames().xKeyframes();
                var y = (PackedKeyframes) file.getAnimation("two").boneAnimations()[0].rotationKeyFrames().xKeyframes();
                assert x.size() == n && y.size() == n;
                assert (row.get(x) == null) == (n < 5 || n > 512);
                var ready = new java.util.concurrent.CyclicBarrier(2);
                var left = pool.submit(() -> { ready.await(); return x.locate(0).keyframe(); });
                var right = pool.submit(() -> { ready.await(); return x.get(1); });
                assert left.get() == right.get() && right.get() == x.get(1);
                assert row.get(x) == null;
                // Editing before any read must detach the correct frame, even on a cold axis.
                var old = y.set(0, x.get(0));
                assert y.set(0, old) == x.get(0) && y.locate(0) == null;
                if (n > 10) assert x.get(9) == y.get(9);
                for (int i = 0; i < n; i++) {
                    same(expectedA.get(i), x.get(i));
                    same(expectedB.get(i), y.get(i));
                }
            }
        }
    }

    private static void same(Keyframe<MathValue> a, Keyframe<MathValue> b) {
        assert a.startValue() == b.startValue() && a.endValue() == b.endValue();
        assert Double.doubleToRawLongBits(a.length()) == Double.doubleToRawLongBits(b.length());
        assert a.easingType() == b.easingType() && b.easingArgs().isEmpty();
    }

    public static void main(String[] args) throws Exception {
        if (!CheckColdClips.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        String ns = "exile_frontier", pack = "mod/" + ns;
        var file = sample(512, EasingType.LINEAR);
        System.clearProperty("exilecraft.optimize.coldClips");
        linearRows();
        assert apply(file, ns, pack) == file;
        var first = file.getAnimation("one").boneAnimations()[0].rotationKeyFrames();
        var second = file.getAnimation("two").boneAnimations()[0].rotationKeyFrames();
        assert first.xKeyframes() instanceof PackedKeyframes;
        assert first.xKeyframes().getFirst() == second.xKeyframes().getFirst();
        assert ((PackedKeyframes) first.xKeyframes()).locate(0).keyframe() == first.xKeyframes().getLast();
        assert ((PackedKeyframes) first.xKeyframes()).locate(-1).keyframe() == first.xKeyframes().getFirst();
        assert first.yKeyframes() != first.zKeyframes() && first.yKeyframes() != second.yKeyframes();
        try {
            first.yKeyframes().get(0);
            throw new AssertionError("Empty axis returned an element");
        } catch (IndexOutOfBoundsException expected) {}
        first.xKeyframes().clear();
        first.yKeyframes().add(second.xKeyframes().getFirst());
        assert second.xKeyframes().size() == 512 && second.yKeyframes().isEmpty();
        var edit = first.yKeyframes();
        assert edit.set(0, second.xKeyframes().get(1)) == second.xKeyframes().getFirst();
        edit.addAll(second.xKeyframes());
        edit.subList(0, 512).clear();
        assert edit.removeFirst() == second.xKeyframes().getLast() && edit.isEmpty();
        assert first.zKeyframes().isEmpty() && second.yKeyframes().isEmpty();
        var unsupported = sample(512, EasingType.STEP);
        var stepped = unsupported.getAnimation("one").boneAnimations()[0].rotationKeyFrames().xKeyframes();
        assert apply(unsupported, ns, pack).getAnimation("one").boneAnimations()[0]
                .rotationKeyFrames().xKeyframes() == stepped;
        file = sample(512, EasingType.LINEAR);
        var original = file.getAnimation("one").boneAnimations()[0];
        assert apply(file, "superbwarfare", "file/override").getAnimation("one").boneAnimations()[0] == original;
        assert apply(file, "unknown", "mod/unknown").getAnimation("one").boneAnimations()[0] == original;
        assert apply(file, ns, "file/override").getAnimation("one").boneAnimations()[0]
                .rotationKeyFrames().xKeyframes() instanceof ObjectArrayList;
        System.setProperty("exilecraft.optimize.coldClips", "true");
        System.setProperty("exilecraft.optimize.animationKeys", "false");
        assert apply(file, ns, pack) == file;
        assert apply(file, "exile_core", "mod/exile_core").getAnimation("one").boneAnimations()[0] == original;
        System.clearProperty("exilecraft.optimize.animationKeys");
        assert apply(file, ns, "user") == file;
        assert apply(file, "exile_core", "mod/exile_core") == file;
        assert file.getAnimation("one").boneAnimations()[0].rotationKeyFrames().xKeyframes() instanceof PackedKeyframes;
        // A second pass over an already indexed clip must decline the cold codec.
        assert apply(file, ns, pack) == file;
        file = sample(512, EasingType.LINEAR);
        for (var skip : List.of(sample(511, EasingType.LINEAR), sample(512, EasingType.STEP),
                sample(45001, EasingType.LINEAR))) assert apply(skip, ns, pack) == skip;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 32; i++) {
                var out = apply(file, ns, pack);
                assert out.animations() instanceof ColdClips && out.animations().size() == 2;
                assert out.getAnimation("missing") == null;
                var one = pool.submit(() -> out.getAnimation("one"));
                var two = pool.submit(() -> out.getAnimation("two"));
                var x = one.get().boneAnimations()[0].rotationKeyFrames().xKeyframes();
                var y = two.get().boneAnimations()[0].rotationKeyFrames().xKeyframes();
                assert one.get() == out.getAnimation("one");
                assert x != y && x.getFirst() == y.getFirst() && x.getFirst() != x.get(1);
                assert Double.doubleToRawLongBits(x.getFirst().length()) == Long.MIN_VALUE;
                x.clear();
                assert y.size() == 512 && file.getAnimation("one").boneAnimations()[0]
                        .rotationKeyFrames().xKeyframes().size() == 512;
            }
        }
        var map = apply(file, ns, pack).animations();
        for (var entry : map.entrySet()) assert entry.getValue().boneAnimations()[0].boneName().equals("arm");
        var clip = map.remove("two");
        assert map.get("two") == null && map.put("two", clip) == null && map.get("two") == clip;
        System.out.println("PASS linear rows, cold clips, pack and size gates, concurrent playback, aliases and map edits");
    }
}
